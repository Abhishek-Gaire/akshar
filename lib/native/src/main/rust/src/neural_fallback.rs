/*
 * Copyright (C) 2026 The Akshar Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * ---
 * Dependency-free INT8 character-level encoder/decoder transformer inference (`TLW1` format,
 * AVX2/NEON quantized dot products, KV-cached beam search and teacher-forced candidate scoring)
 * adapted from NikitHamal/transliteration (`desktop/crates/tlm-core/src/net.rs`, commit
 * `a555f6d3eb253aa35449f85121d07bf9aeda4722`, MIT License, Copyright (c) 2026 Nikit Hamal).
 *
 * Extended by Project Akshar with:
 * - Cooperative atomic generation cancellation between encoder/decoder steps;
 * - Optional per-row packed INT4 (`TLW4`, kind=3) weight support for size/quality evaluation;
 * - Lazy filesystem loading, explicit idle memory unload, and live memory footprint reporting;
 * - Zero network code and zero bundled weights (Strict Offline / F-Droid compliant).
 */

use std::collections::HashMap;
use std::fs;
use std::path::Path;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, Mutex, OnceLock};

const MAX_IN: usize = 1024;
const G_RANGE: f32 = 8.0;
const G_RES: f32 = 64.0;

static CANCEL_GENERATION: AtomicU64 = AtomicU64::new(1);
static ENGINE_SLOT: OnceLock<Mutex<Option<LoadedNeuralEngine>>> = OnceLock::new();

fn slot() -> &'static Mutex<Option<LoadedNeuralEngine>> {
    ENGINE_SLOT.get_or_init(|| Mutex::new(None))
}

pub fn cancel_all() -> u64 {
    CANCEL_GENERATION.fetch_add(1, Ordering::SeqCst) + 1
}

pub fn current_generation() -> u64 {
    CANCEL_GENERATION.load(Ordering::Acquire)
}

#[inline]
fn is_cancelled(cancel_gen: u64) -> bool {
    cancel_gen != 0 && CANCEL_GENERATION.load(Ordering::Relaxed) != cancel_gen
}

fn rd_u16(b: &[u8], o: usize) -> usize {
    u16::from_le_bytes([b[o], b[o + 1]]) as usize
}

fn rd_u32(b: &[u8], o: usize) -> usize {
    u32::from_le_bytes([b[o], b[o + 1], b[o + 2], b[o + 3]]) as usize
}

fn rd_f32(b: &[u8], o: usize) -> f32 {
    f32::from_le_bytes([b[o], b[o + 1], b[o + 2], b[o + 3]])
}

struct RawTensor {
    dims: Vec<usize>,
    kind: u8,
    scale: f32,
    row_scales_off: usize,
    off: usize,
}

/// Parsed `TLW1` (INT8) or `TLW4` (INT8 + optional kind=3 packed INT4) weight file.
pub struct Weights {
    data: Arc<Vec<u8>>,
    tensors: HashMap<String, RawTensor>,
}

impl Weights {
    pub fn parse(bytes: Vec<u8>) -> Result<Self, String> {
        let b = &bytes;
        if b.len() < 8 || (&b[..4] != b"TLW1" && &b[..4] != b"TLW4") {
            return Err("invalid weight header (expected TLW1 or TLW4)".into());
        }
        let n = rd_u32(b, 4);
        let mut o = 8usize;
        let mut tensors = HashMap::with_capacity(n);
        for _ in 0..n {
            if o + 2 > b.len() {
                return Err("truncated tensor name length".into());
            }
            let nl = rd_u16(b, o);
            o += 2;
            if o + nl + 2 > b.len() {
                return Err("truncated tensor header".into());
            }
            let name = String::from_utf8_lossy(&b[o..o + nl]).into_owned();
            o += nl;
            let kind = b[o];
            let nd = b[o + 1] as usize;
            o += 2;
            if o + nd * 4 > b.len() {
                return Err("truncated tensor dims".into());
            }
            let mut dims = Vec::with_capacity(nd);
            for _ in 0..nd {
                dims.push(rd_u32(b, o));
                o += 4;
            }
            let cnt: usize = dims.iter().try_fold(1usize, |acc, &v| acc.checked_mul(v))
                .ok_or_else(|| "tensor dimension overflow".to_string())?;
            let (scale, row_scales_off, size) = match kind {
                // f32
                0 => (1.0f32, 0usize, cnt * 4),
                // per-tensor int8
                1 => {
                    if o + 4 > b.len() {
                        return Err("truncated int8 scale".into());
                    }
                    let s = rd_f32(b, o);
                    o += 4;
                    (s, 0usize, cnt)
                }
                // per-row int8
                2 => {
                    if dims.is_empty() {
                        return Err("per-row int8 tensor has 0 dims".into());
                    }
                    let rows = dims[0];
                    let rso = o;
                    if o + rows * 4 > b.len() {
                        return Err("truncated per-row int8 scales".into());
                    }
                    o += rows * 4;
                    (1.0f32, rso, cnt)
                }
                // per-row packed signed int4 (two nibbles per byte, low nibble first; [-8..7])
                3 => {
                    if dims.len() < 2 {
                        return Err("per-row int4 tensor requires 2 dims".into());
                    }
                    let rows = dims[0];
                    let cols = dims[1];
                    let rso = o;
                    if o + rows * 4 > b.len() {
                        return Err("truncated per-row int4 scales".into());
                    }
                    o += rows * 4;
                    let row_bytes = (cols + 1) / 2;
                    (1.0f32, rso, rows * row_bytes)
                }
                other => return Err(format!("unsupported tensor kind {other}")),
            };
            if o + size > b.len() {
                return Err(format!("truncated tensor payload for {name}"));
            }
            tensors.insert(
                name,
                RawTensor {
                    dims,
                    kind,
                    scale,
                    row_scales_off,
                    off: o,
                },
            );
            o += size;
        }
        Ok(Self {
            data: Arc::new(bytes),
            tensors,
        })
    }

    pub fn raw_bytes_len(&self) -> usize {
        self.data.len()
    }

    fn raw(&self, name: &str) -> Result<&RawTensor, String> {
        self.tensors
            .get(name)
            .ok_or_else(|| format!("missing tensor {name}"))
    }

    fn floats(&self, name: &str) -> Result<Vec<f32>, String> {
        let r = self.raw(name)?;
        let n: usize = r.dims.iter().product();
        match r.kind {
            0 => Ok((0..n).map(|i| rd_f32(&self.data, r.off + 4 * i)).collect()),
            1 => Ok((0..n)
                .map(|i| self.data[r.off + i] as i8 as f32 * r.scale)
                .collect()),
            2 => {
                let rows = r.dims[0];
                let cols = n / rows.max(1);
                let mut out = Vec::with_capacity(n);
                for row in 0..rows {
                    let s = rd_f32(&self.data, r.row_scales_off + row * 4);
                    for col in 0..cols {
                        out.push(self.data[r.off + row * cols + col] as i8 as f32 * s);
                    }
                }
                Ok(out)
            }
            3 => {
                let rows = r.dims[0];
                let cols = r.dims[1];
                let row_bytes = (cols + 1) / 2;
                let mut out = Vec::with_capacity(n);
                for row in 0..rows {
                    let s = rd_f32(&self.data, r.row_scales_off + row * 4);
                    let base = r.off + row * row_bytes;
                    for col in 0..cols {
                        let byte = self.data[base + (col >> 1)];
                        let nib = if (col & 1) == 0 {
                            unpack_signed_nibble(byte & 0x0F)
                        } else {
                            unpack_signed_nibble((byte >> 4) & 0x0F)
                        };
                        out.push(nib as f32 * s);
                    }
                }
                Ok(out)
            }
            k => Err(format!("unsupported float decode kind {k}")),
        }
    }

    fn lin(&self, prefix: &str) -> Result<Lin, String> {
        let r = self.raw(&format!("{prefix}.weight"))?;
        if r.dims.len() < 2 {
            return Err(format!("linear weight {prefix}.weight is not 2D"));
        }
        let bias = self.floats(&format!("{prefix}.bias"))?;
        let row_scales = if r.kind == 2 || r.kind == 3 {
            let rows = r.dims[0];
            (0..rows)
                .map(|i| rd_f32(&self.data, r.row_scales_off + i * 4))
                .collect()
        } else {
            Vec::new()
        };
        Ok(Lin {
            data: self.data.clone(),
            off: r.off,
            kind: r.kind,
            scale: r.scale,
            row_scales,
            n_out: r.dims[0],
            n_in: r.dims[1],
            b: bias,
        })
    }

    fn norm(&self, prefix: &str) -> Result<LNorm, String> {
        Ok(LNorm {
            g: self.floats(&format!("{prefix}.weight"))?,
            b: self.floats(&format!("{prefix}.bias"))?,
        })
    }
}

#[inline]
fn unpack_signed_nibble(n: u8) -> i8 {
    // Sign-extend 4-bit two's complement [0..15] -> [-8..7]
    ((n << 4) as i8) >> 4
}

struct Lin {
    data: Arc<Vec<u8>>,
    off: usize,
    kind: u8,
    scale: f32,
    row_scales: Vec<f32>,
    n_out: usize,
    n_in: usize,
    b: Vec<f32>,
}

fn dot_i8_scalar(w: &[i8], x: &[i8]) -> i32 {
    w.iter().zip(x).map(|(a, b)| *a as i32 * *b as i32).sum()
}

#[cfg(target_arch = "x86_64")]
#[target_feature(enable = "avx2")]
unsafe fn dot_i8_avx2(w: &[i8], x: &[i8]) -> i32 {
    use std::arch::x86_64::*;
    let n = w.len().min(x.len());
    let ones = _mm256_set1_epi16(1);
    let mut acc = _mm256_setzero_si256();
    let mut i = 0;
    while i + 32 <= n {
        let a = _mm256_loadu_si256(w.as_ptr().add(i) as *const __m256i);
        let b = _mm256_loadu_si256(x.as_ptr().add(i) as *const __m256i);
        let p = _mm256_maddubs_epi16(_mm256_sign_epi8(a, a), _mm256_sign_epi8(b, a));
        acc = _mm256_add_epi32(acc, _mm256_madd_epi16(p, ones));
        i += 32;
    }
    let lo = _mm256_castsi256_si128(acc);
    let hi = _mm256_extracti128_si256(acc, 1);
    let s = _mm_add_epi32(lo, hi);
    let s = _mm_add_epi32(s, _mm_shuffle_epi32(s, 0b01_00_11_10));
    let s = _mm_add_epi32(s, _mm_shuffle_epi32(s, 0b10_11_00_01));
    _mm_cvtsi128_si32(s) + dot_i8_scalar(&w[i..n], &x[i..n])
}

#[cfg(target_arch = "aarch64")]
fn dot_i8_neon(w: &[i8], x: &[i8]) -> i32 {
    use std::arch::aarch64::*;
    let n = w.len().min(x.len());
    let mut i = 0;
    // SAFETY: NEON is mandatory on aarch64 and every load stays within slice bounds.
    unsafe {
        let mut acc = vdupq_n_s32(0);
        while i + 16 <= n {
            let a = vld1q_s8(w.as_ptr().add(i));
            let b = vld1q_s8(x.as_ptr().add(i));
            acc = vpadalq_s16(acc, vmull_s8(vget_low_s8(a), vget_low_s8(b)));
            acc = vpadalq_s16(acc, vmull_s8(vget_high_s8(a), vget_high_s8(b)));
            i += 16;
        }
        vaddvq_s32(acc) + dot_i8_scalar(&w[i..n], &x[i..n])
    }
}

#[inline]
pub fn dot_i8(w: &[i8], x: &[i8]) -> i32 {
    #[cfg(target_arch = "x86_64")]
    {
        if std::is_x86_feature_detected!("avx2") {
            // SAFETY: AVX2 availability verified above.
            return unsafe { dot_i8_avx2(w, x) };
        }
    }
    #[cfg(target_arch = "aarch64")]
    {
        return dot_i8_neon(w, x);
    }
    #[allow(unreachable_code)]
    dot_i8_scalar(w, x)
}

/// Computes dot product between a packed signed int4 weight row (2 nibbles per byte, low first)
/// and an int8 activation vector.
pub fn dot_i4_packed(packed_w: &[u8], x: &[i8]) -> i32 {
    let mut acc = 0i32;
    let n = x.len();
    let pairs = n >> 1;
    for i in 0..pairs {
        let byte = packed_w[i];
        let w0 = unpack_signed_nibble(byte & 0x0F) as i32;
        let w1 = unpack_signed_nibble((byte >> 4) & 0x0F) as i32;
        acc += w0 * x[2 * i] as i32 + w1 * x[2 * i + 1] as i32;
    }
    if (n & 1) == 1 {
        let w0 = unpack_signed_nibble(packed_w[pairs] & 0x0F) as i32;
        acc += w0 * x[n - 1] as i32;
    }
    acc
}

impl Lin {
    #[inline]
    fn mv(&self, x: &[f32], y: &mut [f32]) {
        let n = self.n_in;
        debug_assert!(n <= MAX_IN);
        let mut xq = [0i8; MAX_IN];
        let mx = x[..n].iter().fold(0f32, |m, v| m.max(v.abs()));
        let sx = if mx > 0.0 { mx / 127.0 } else { 1.0 };
        let inv = 1.0 / sx;
        for (q, v) in xq.iter_mut().zip(&x[..n]) {
            *q = (v * inv).round().clamp(-127.0, 127.0) as i8;
        }
        match self.kind {
            1 => {
                let bytes = &self.data[self.off..self.off + self.n_out * n];
                // SAFETY: u8 and i8 have identical layout and alignment.
                let w: &[i8] = unsafe {
                    std::slice::from_raw_parts(bytes.as_ptr() as *const i8, bytes.len())
                };
                let k = sx * self.scale;
                for (o, row) in w.chunks_exact(n).enumerate() {
                    y[o] = dot_i8(row, &xq[..n]) as f32 * k + self.b[o];
                }
            }
            2 => {
                let bytes = &self.data[self.off..self.off + self.n_out * n];
                // SAFETY: u8 and i8 have identical layout and alignment.
                let w: &[i8] = unsafe {
                    std::slice::from_raw_parts(bytes.as_ptr() as *const i8, bytes.len())
                };
                for (o, row) in w.chunks_exact(n).enumerate() {
                    y[o] = dot_i8(row, &xq[..n]) as f32 * (sx * self.row_scales[o]) + self.b[o];
                }
            }
            3 => {
                let row_bytes = (n + 1) / 2;
                let bytes = &self.data[self.off..self.off + self.n_out * row_bytes];
                for (o, row) in bytes.chunks_exact(row_bytes).enumerate() {
                    y[o] = dot_i4_packed(row, &xq[..n]) as f32 * (sx * self.row_scales[o])
                        + self.b[o];
                }
            }
            _ => {
                for o in 0..self.n_out {
                    let mut sum = self.b[o];
                    let base = self.off + o * n * 4;
                    for i in 0..n {
                        sum += rd_f32(&self.data, base + i * 4) * x[i];
                    }
                    y[o] = sum;
                }
            }
        }
    }
}

struct LNorm {
    g: Vec<f32>,
    b: Vec<f32>,
}

impl LNorm {
    fn apply(&self, x: &[f32], y: &mut [f32]) {
        let n = self.g.len();
        let mu = x[..n].iter().sum::<f32>() / n as f32;
        let var = x[..n].iter().map(|v| (v - mu) * (v - mu)).sum::<f32>() / n as f32;
        let inv = 1.0 / (var + 1e-5).sqrt();
        for i in 0..n {
            y[i] = (x[i] - mu) * inv * self.g[i] + self.b[i];
        }
    }
}

fn erf_approx(x: f32) -> f32 {
    let s = if x < 0.0 { -1.0 } else { 1.0 };
    let a = x.abs();
    let t = 1.0 / (1.0 + 0.3275911 * a);
    let y = 1.0
        - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t
            + 0.254829592)
            * t
            * (-a * a).exp();
    s * y
}

fn gelu_table() -> Vec<f32> {
    let n = (2.0 * G_RANGE * G_RES) as usize + 2;
    (0..n)
        .map(|i| {
            let x = i as f32 / G_RES - G_RANGE;
            0.5 * x * (1.0 + erf_approx(x * 0.707_106_77))
        })
        .collect()
}

fn gelu_in_place(t: &[f32], a: &mut [f32]) {
    for v in a.iter_mut() {
        let x = *v;
        *v = if x >= G_RANGE {
            x
        } else if x <= -G_RANGE {
            0.0
        } else {
            let p = (x + G_RANGE) * G_RES;
            let i = p as usize;
            let f = p - i as f32;
            t[i] + (t[i + 1] - t[i]) * f
        };
    }
}

fn dot_f32(a: &[f32], b: &[f32]) -> f32 {
    let mut s = [0f32; 4];
    for (ac, bc) in a.chunks_exact(4).zip(b.chunks_exact(4)) {
        for k in 0..4 {
            s[k] += ac[k] * bc[k];
        }
    }
    let r = a.len() & !3;
    let mut t = (s[0] + s[1]) + (s[2] + s[3]);
    for i in r..a.len() {
        t += a[i] * b[i];
    }
    t
}

fn attend(
    q: &[f32],
    k: &[f32],
    v: &[f32],
    n: usize,
    out: &mut [f32],
    heads: usize,
    d: usize,
    sc: &mut [f32],
) {
    let dk = d / heads;
    let scale = 1.0 / (dk as f32).sqrt();
    for h in 0..heads {
        let ho = h * dk;
        let qh = &q[ho..ho + dk];
        let mut mx = f32::MIN;
        for j in 0..n {
            let s = dot_f32(qh, &k[j * d + ho..j * d + ho + dk]) * scale;
            sc[j] = s;
            if s > mx {
                mx = s;
            }
        }
        let mut z = 0.0f32;
        for s in sc.iter_mut().take(n) {
            *s = (*s - mx).exp();
            z += *s;
        }
        let inv = 1.0 / z;
        let o = &mut out[ho..ho + dk];
        o.fill(0.0);
        for j in 0..n {
            let p = sc[j] * inv;
            let vv = &v[j * d + ho..j * d + ho + dk];
            for i in 0..dk {
                o[i] += p * vv[i];
            }
        }
    }
}

struct EncL {
    n1: LNorm,
    q: Lin,
    k: Lin,
    v: Lin,
    o: Lin,
    n2: LNorm,
    fa: Lin,
    fb: Lin,
}

struct DecL {
    n1: LNorm,
    sq: Lin,
    sk: Lin,
    sv: Lin,
    so: Lin,
    n2: LNorm,
    cq: Lin,
    ck: Lin,
    cv: Lin,
    co: Lin,
    n3: LNorm,
    fa: Lin,
    fb: Lin,
}

pub struct Enc {
    pub ids: Vec<usize>,
    ck: Vec<Vec<f32>>,
    cv: Vec<Vec<f32>>,
}

#[derive(Clone)]
struct Dec {
    k: Vec<Vec<f32>>,
    v: Vec<Vec<f32>>,
}

struct Scratch {
    x: Vec<f32>,
    y: Vec<f32>,
    q: Vec<f32>,
    a: Vec<f32>,
    tmp: Vec<f32>,
    ff: Vec<f32>,
    sc: Vec<f32>,
}

pub struct Seq2Seq {
    d: usize,
    heads: usize,
    n_tgt: usize,
    se: Vec<f32>,
    sp: Vec<f32>,
    te: Vec<f32>,
    tp: Vec<f32>,
    ne: LNorm,
    nd: LNorm,
    out: Lin,
    enc: Vec<EncL>,
    dec: Vec<DecL>,
    max_pos: usize,
    ff_dim: usize,
    gelu: Vec<f32>,
    weight_bytes: usize,
}

impl Seq2Seq {
    pub fn new(
        w: &Weights,
        d: usize,
        heads: usize,
        n_enc: usize,
        n_dec: usize,
        n_tgt: usize,
    ) -> Result<Self, String> {
        let mut enc = Vec::with_capacity(n_enc);
        for l in 0..n_enc {
            let p = format!("enc.{l}");
            enc.push(EncL {
                n1: w.norm(&format!("{p}.n1"))?,
                q: w.lin(&format!("{p}.att.q"))?,
                k: w.lin(&format!("{p}.att.k"))?,
                v: w.lin(&format!("{p}.att.v"))?,
                o: w.lin(&format!("{p}.att.o"))?,
                n2: w.norm(&format!("{p}.n2"))?,
                fa: w.lin(&format!("{p}.ff.a"))?,
                fb: w.lin(&format!("{p}.ff.b"))?,
            });
        }
        let mut dec = Vec::with_capacity(n_dec);
        for l in 0..n_dec {
            let p = format!("dec.{l}");
            dec.push(DecL {
                n1: w.norm(&format!("{p}.n1"))?,
                sq: w.lin(&format!("{p}.sa.q"))?,
                sk: w.lin(&format!("{p}.sa.k"))?,
                sv: w.lin(&format!("{p}.sa.v"))?,
                so: w.lin(&format!("{p}.sa.o"))?,
                n2: w.norm(&format!("{p}.n2"))?,
                cq: w.lin(&format!("{p}.ca.q"))?,
                ck: w.lin(&format!("{p}.ca.k"))?,
                cv: w.lin(&format!("{p}.ca.v"))?,
                co: w.lin(&format!("{p}.ca.o"))?,
                n3: w.norm(&format!("{p}.n3"))?,
                fa: w.lin(&format!("{p}.ff.a"))?,
                fb: w.lin(&format!("{p}.ff.b"))?,
            });
        }
        let tp = w.floats("tp.weight")?;
        let ff_dim = enc[0].fa.n_out;
        Ok(Self {
            d,
            heads,
            n_tgt,
            se: w.floats("se.weight")?,
            sp: w.floats("sp.weight")?,
            te: w.floats("te.weight")?,
            max_pos: tp.len() / d.max(1),
            tp,
            ne: w.norm("ne")?,
            nd: w.norm("nd")?,
            out: w.lin("out")?,
            enc,
            dec,
            ff_dim,
            gelu: gelu_table(),
            weight_bytes: w.raw_bytes_len(),
        })
    }

    fn scratch(&self) -> Scratch {
        let d = self.d;
        Scratch {
            x: vec![0.0; d],
            y: vec![0.0; d],
            q: vec![0.0; d],
            a: vec![0.0; d],
            tmp: vec![0.0; d],
            ff: vec![0.0; self.ff_dim],
            sc: vec![0.0; 128],
        }
    }

    fn new_dec(&self) -> Dec {
        let n = self.max_pos * self.d;
        Dec {
            k: vec![vec![0.0; n]; self.dec.len()],
            v: vec![vec![0.0; n]; self.dec.len()],
        }
    }

    pub fn encode(&self, src: &[usize], cancel_gen: u64) -> Option<Enc> {
        if is_cancelled(cancel_gen) {
            return None;
        }
        let d = self.d;
        let s = src.len();
        let sqrt_d = (d as f32).sqrt();
        let mut x = vec![0f32; s * d];
        for i in 0..s {
            for j in 0..d {
                x[i * d + j] = self.se[src[i] * d + j] * sqrt_d + self.sp[i * d + j];
            }
        }
        let mut y = vec![0f32; s * d];
        let (mut q, mut k, mut v, mut a) = (
            vec![0f32; s * d],
            vec![0f32; s * d],
            vec![0f32; s * d],
            vec![0f32; s * d],
        );
        let mut tmp = vec![0f32; d];
        let mut ff = vec![0f32; self.ff_dim];
        let mut sc = vec![0f32; s.max(1)];
        for l in &self.enc {
            if is_cancelled(cancel_gen) {
                return None;
            }
            for i in 0..s {
                let r = i * d..(i + 1) * d;
                l.n1.apply(&x[r.clone()], &mut y[r.clone()]);
                l.q.mv(&y[r.clone()], &mut q[r.clone()]);
                l.k.mv(&y[r.clone()], &mut k[r.clone()]);
                l.v.mv(&y[r.clone()], &mut v[r.clone()]);
            }
            for i in 0..s {
                let r = i * d..(i + 1) * d;
                attend(&q[r.clone()], &k, &v, s, &mut a[r.clone()], self.heads, d, &mut sc);
                l.o.mv(&a[r.clone()], &mut tmp);
                for j in 0..d {
                    x[i * d + j] += tmp[j];
                }
            }
            for i in 0..s {
                let r = i * d..(i + 1) * d;
                l.n2.apply(&x[r.clone()], &mut y[r.clone()]);
                l.fa.mv(&y[r.clone()], &mut ff);
                gelu_in_place(&self.gelu, &mut ff);
                l.fb.mv(&ff, &mut tmp);
                for j in 0..d {
                    x[i * d + j] += tmp[j];
                }
            }
        }
        if is_cancelled(cancel_gen) {
            return None;
        }
        let mut mem = vec![0f32; s * d];
        for i in 0..s {
            let r = i * d..(i + 1) * d;
            self.ne.apply(&x[r.clone()], &mut mem[r]);
        }
        let mut ck = vec![vec![0f32; s * d]; self.dec.len()];
        let mut cv = vec![vec![0f32; s * d]; self.dec.len()];
        for (li, l) in self.dec.iter().enumerate() {
            for i in 0..s {
                let r = i * d..(i + 1) * d;
                l.ck.mv(&mem[r.clone()], &mut ck[li][r.clone()]);
                l.cv.mv(&mem[r.clone()], &mut cv[li][r]);
            }
        }
        Some(Enc {
            ids: src.to_vec(),
            ck,
            cv,
        })
    }

    fn step(
        &self,
        e: &Enc,
        st: &mut Dec,
        token: usize,
        pos: usize,
        r: &mut Scratch,
        out: &mut [f32],
    ) {
        let d = self.d;
        let sqrt_d = (d as f32).sqrt();
        for j in 0..d {
            r.x[j] = self.te[token * d + j] * sqrt_d + self.tp[pos * d + j];
        }
        let s = e.ids.len();
        for (li, l) in self.dec.iter().enumerate() {
            l.n1.apply(&r.x, &mut r.y);
            l.sq.mv(&r.y, &mut r.q);
            l.sk.mv(&r.y, &mut st.k[li][pos * d..(pos + 1) * d]);
            l.sv.mv(&r.y, &mut st.v[li][pos * d..(pos + 1) * d]);
            attend(&r.q, &st.k[li], &st.v[li], pos + 1, &mut r.a, self.heads, d, &mut r.sc);
            l.so.mv(&r.a, &mut r.tmp);
            for j in 0..d {
                r.x[j] += r.tmp[j];
            }
            l.n2.apply(&r.x, &mut r.y);
            l.cq.mv(&r.y, &mut r.q);
            attend(&r.q, &e.ck[li], &e.cv[li], s, &mut r.a, self.heads, d, &mut r.sc);
            l.co.mv(&r.a, &mut r.tmp);
            for j in 0..d {
                r.x[j] += r.tmp[j];
            }
            l.n3.apply(&r.x, &mut r.y);
            l.fa.mv(&r.y, &mut r.ff);
            gelu_in_place(&self.gelu, &mut r.ff);
            l.fb.mv(&r.ff, &mut r.tmp);
            for j in 0..d {
                r.x[j] += r.tmp[j];
            }
        }
        self.nd.apply(&r.x, &mut r.y);
        self.out.mv(&r.y, out);
        let mx = out[..self.n_tgt].iter().cloned().fold(f32::MIN, f32::max);
        let z: f32 = out[..self.n_tgt].iter().map(|v| (v - mx).exp()).sum();
        let lz = mx + z.ln();
        for v in out[..self.n_tgt].iter_mut() {
            *v -= lz;
        }
    }

    pub fn score(&self, e: &Enc, seqs: &[Vec<usize>], cancel_gen: u64) -> Option<Vec<f32>> {
        let mut r = self.scratch();
        let mut st = self.new_dec();
        let mut order: Vec<usize> = (0..seqs.len()).collect();
        order.sort_by(|&a, &b| seqs[a].cmp(&seqs[b]));
        let mut lp: Vec<Vec<f32>> = vec![vec![0.0; self.n_tgt.max(self.out.n_out)]; self.max_pos];
        let mut consumed: Vec<usize> = Vec::new();
        let mut res = vec![-1e9f32; seqs.len()];
        for &ci in &order {
            if is_cancelled(cancel_gen) {
                return None;
            }
            let t = &seqs[ci];
            if t.len() < 2 || t.len() > self.max_pos {
                continue;
            }
            let mut common = 0;
            while common < consumed.len()
                && common < t.len() - 1
                && consumed[common] == t[common]
            {
                common += 1;
            }
            consumed.truncate(common);
            for j in common..t.len() - 1 {
                if is_cancelled(cancel_gen) {
                    return None;
                }
                self.step(e, &mut st, t[j], j, &mut r, &mut lp[j]);
                consumed.push(t[j]);
            }
            let mut s = 0.0;
            for j in 0..t.len() - 1 {
                s += lp[j][t[j + 1]];
            }
            res[ci] = s;
        }
        Some(res)
    }

    pub fn beam(&self, e: &Enc, k: usize, cancel_gen: u64) -> Option<Vec<(Vec<usize>, f32)>> {
        let k = k.clamp(1, 8);
        let v = self.n_tgt;
        let mut r = self.scratch();
        let mut states: Vec<Dec> = (0..k).map(|_| self.new_dec()).collect();
        let mut ys: Vec<Vec<usize>> = (0..k).map(|_| vec![1]).collect();
        let mut sc: Vec<f32> = (0..k).map(|i| if i == 0 { 0.0 } else { -1e9 }).collect();
        let mut fin = vec![false; k];
        let mut lp = vec![0f32; self.n_tgt.max(self.out.n_out)];
        let max_steps = 34.min(self.max_pos.saturating_sub(1));
        for _ in 0..max_steps {
            if is_cancelled(cancel_gen) {
                return None;
            }
            let l = ys[0].len();
            let mut cand: Vec<(f32, usize, usize)> = Vec::with_capacity(k * v);
            for b in 0..k {
                if fin[b] {
                    cand.push((sc[b], b, 0));
                    continue;
                }
                if sc[b] < -5e8 {
                    continue;
                }
                self.step(e, &mut states[b], ys[b][l - 1], l - 1, &mut r, &mut lp);
                for t in 2..v {
                    cand.push((sc[b] + lp[t], b, t));
                }
            }
            if cand.is_empty() {
                break;
            }
            cand.sort_by(|a, b| {
                b.0.partial_cmp(&a.0)
                    .unwrap_or(std::cmp::Ordering::Equal)
                    .then((a.1 * v + a.2).cmp(&(b.1 * v + b.2)))
            });
            let n = k.min(cand.len());
            let mut nys = Vec::with_capacity(k);
            let mut nst: Vec<Dec> = Vec::with_capacity(k);
            let mut nfin = Vec::with_capacity(k);
            let mut nsc = Vec::with_capacity(k);
            for &(s, b, t) in cand.iter().take(n) {
                let mut y = ys[b].clone();
                y.push(t);
                nys.push(y);
                nst.push(states[b].clone());
                nfin.push(fin[b] || t == 2);
                nsc.push(s);
            }
            while nys.len() < k {
                let mut y = ys[0].clone();
                y.push(0);
                nys.push(y);
                nst.push(states[0].clone());
                nfin.push(true);
                nsc.push(-1e9);
            }
            ys = nys;
            states = nst;
            fin = nfin;
            sc = nsc;
            if fin.iter().all(|&f| f) {
                break;
            }
        }
        let mut out: Vec<(Vec<usize>, f32)> = Vec::new();
        for b in 0..k {
            let mut w = Vec::new();
            for &t in ys[b].iter().skip(1) {
                if t == 0 || t == 2 {
                    break;
                }
                w.push(t);
            }
            if !w.is_empty() && sc[b] > -1e8 && !out.iter().any(|(x, _)| *x == w) {
                out.push((w, sc[b]));
            }
        }
        Some(out)
    }

    pub fn estimated_memory_bytes(&self) -> usize {
        let float_elems = self.se.len()
            + self.sp.len()
            + self.te.len()
            + self.tp.len()
            + self.gelu.len()
            + self.ne.g.len() * 2
            + self.nd.g.len() * 2;
        self.weight_bytes + float_elems * 4
    }
}

pub struct ModelMeta {
    pub d: usize,
    pub heads: usize,
    pub n_enc: usize,
    pub n_dec: usize,
    pub max_src: usize,
    pub src_vocab: HashMap<char, usize>,
    pub ne_tag_id: usize,
    pub tgt_chars: Vec<String>,
    pub tgt_char_to_id: HashMap<char, usize>,
}

impl ModelMeta {
    pub fn parse(text: &str) -> Result<Self, String> {
        let mut d = 0usize;
        let mut heads = 0usize;
        let mut n_enc = 0usize;
        let mut n_dec = 0usize;
        let mut max_src = 34usize;
        let mut section = 0u8; // 0 = header, 1 = #src, 2 = #tgt
        let mut src_tokens = Vec::new();
        let mut tgt_tokens = Vec::new();

        for raw in text.lines() {
            let line = raw.trim_end_matches('\r');
            if line.is_empty() {
                continue;
            }
            if line == "#src" {
                section = 1;
                continue;
            }
            if line == "#tgt" {
                section = 2;
                continue;
            }
            match section {
                0 => {
                    let mut parts = line.split('\t');
                    let key = parts.next().unwrap_or("");
                    let val = parts.next().unwrap_or("");
                    match key {
                        "d" => d = val.parse().unwrap_or(0),
                        "h" => heads = val.parse().unwrap_or(0),
                        "enc" => n_enc = val.parse().unwrap_or(0),
                        "dec" => n_dec = val.parse().unwrap_or(0),
                        "max_src" => max_src = val.parse().unwrap_or(34),
                        _ => {}
                    }
                }
                1 => src_tokens.push(line.to_string()),
                2 => tgt_tokens.push(line.to_string()),
                _ => {}
            }
        }
        if d == 0 || heads == 0 || n_enc == 0 || n_dec == 0 || tgt_tokens.len() < 4 {
            return Err("invalid or incomplete model.meta".into());
        }
        let mut src_vocab = HashMap::new();
        let mut ne_tag_id = 1usize;
        for (idx, tok) in src_tokens.iter().enumerate() {
            if tok == "<ne>" {
                ne_tag_id = idx;
            } else if tok.chars().count() == 1 {
                if let Some(ch) = tok.chars().next() {
                    src_vocab.insert(ch, idx);
                }
            }
        }
        let mut tgt_char_to_id = HashMap::new();
        for (idx, tok) in tgt_tokens.iter().enumerate() {
            if tok.chars().count() == 1 {
                if let Some(ch) = tok.chars().next() {
                    tgt_char_to_id.insert(ch, idx);
                }
            }
        }
        Ok(Self {
            d,
            heads,
            n_enc,
            n_dec,
            max_src,
            src_vocab,
            ne_tag_id,
            tgt_chars: tgt_tokens,
            tgt_char_to_id,
        })
    }

    pub fn encode_roman(&self, roman: &str) -> Vec<usize> {
        let mut ids = Vec::with_capacity(roman.len().min(self.max_src - 1) + 1);
        ids.push(self.ne_tag_id);
        for ch in roman.chars() {
            if ids.len() >= self.max_src {
                break;
            }
            let lower = ch.to_ascii_lowercase();
            if let Some(&id) = self.src_vocab.get(&lower) {
                ids.push(id);
            }
        }
        ids
    }

    pub fn encode_target(&self, devanagari: &str) -> Option<Vec<usize>> {
        let mut ids = Vec::with_capacity(devanagari.chars().count() + 2);
        ids.push(1); // <bos>
        for ch in devanagari.chars() {
            let &id = self.tgt_char_to_id.get(&ch)?;
            ids.push(id);
        }
        ids.push(2); // <eos>
        Some(ids)
    }

    pub fn decode_target(&self, ids: &[usize]) -> String {
        let mut out = String::with_capacity(ids.len() * 3);
        for &id in ids {
            if id >= 3 && id < self.tgt_chars.len() {
                out.push_str(&self.tgt_chars[id]);
            }
        }
        out
    }
}

pub struct LoadedNeuralEngine {
    pub meta: ModelMeta,
    pub model: Seq2Seq,
}

impl LoadedNeuralEngine {
    pub fn load_from_paths(weights_path: &Path, meta_path: &Path) -> Result<Self, String> {
        let meta_text =
            fs::read_to_string(meta_path).map_err(|e| format!("failed reading meta: {e}"))?;
        let meta = ModelMeta::parse(&meta_text)?;
        let weight_bytes =
            fs::read(weights_path).map_err(|e| format!("failed reading weights: {e}"))?;
        let weights = Weights::parse(weight_bytes)?;
        let model = Seq2Seq::new(
            &weights,
            meta.d,
            meta.heads,
            meta.n_enc,
            meta.n_dec,
            meta.tgt_chars.len(),
        )?;
        Ok(Self { meta, model })
    }

    pub fn beam_search(
        &self,
        roman: &str,
        beam_size: usize,
        max_results: usize,
        cancel_gen: u64,
    ) -> Option<Vec<(String, f32)>> {
        let ids = self.meta.encode_roman(roman);
        if ids.len() <= 1 {
            return Some(Vec::new());
        }
        let enc = self.model.encode(&ids, cancel_gen)?;
        let raw = self.model.beam(&enc, beam_size, cancel_gen)?;
        let mut out = Vec::with_capacity(raw.len().min(max_results));
        for (toks, lp) in raw.into_iter().take(max_results) {
            let text = self.meta.decode_target(&toks);
            if !text.is_empty() {
                out.push((text, lp));
            }
        }
        Some(out)
    }

    pub fn score_candidates(
        &self,
        roman: &str,
        candidates: &[&str],
        cancel_gen: u64,
    ) -> Option<Vec<f32>> {
        let ids = self.meta.encode_roman(roman);
        if ids.len() <= 1 {
            return Some(vec![-1e9; candidates.len()]);
        }
        let enc = self.model.encode(&ids, cancel_gen)?;
        let mut seqs = Vec::with_capacity(candidates.len());
        let mut valid = Vec::with_capacity(candidates.len());
        for &c in candidates {
            if let Some(seq) = self.meta.encode_target(c) {
                seqs.push(seq);
                valid.push(true);
            } else {
                seqs.push(Vec::new());
                valid.push(false);
            }
        }
        let scores = self.model.score(&enc, &seqs, cancel_gen)?;
        Some(
            scores
                .into_iter()
                .zip(valid)
                .map(|(s, ok)| if ok { s } else { -1e9 })
                .collect(),
        )
    }
}

pub fn load_global(weights_path: &str, meta_path: &str) -> Result<(), String> {
    let engine = LoadedNeuralEngine::load_from_paths(Path::new(weights_path), Path::new(meta_path))?;
    let mut guard = slot().lock().map_err(|_| "engine lock poisoned".to_string())?;
    *guard = Some(engine);
    Ok(())
}

pub fn unload_global() {
    if let Ok(mut guard) = slot().lock() {
        *guard = None;
    }
}

pub fn is_loaded_global() -> bool {
    slot().lock().map(|g| g.is_some()).unwrap_or(false)
}

pub fn memory_bytes_global() -> usize {
    slot()
        .lock()
        .ok()
        .and_then(|g| g.as_ref().map(|e| e.model.estimated_memory_bytes()))
        .unwrap_or(0)
}

pub fn beam_search_global(
    roman: &str,
    beam_size: usize,
    max_results: usize,
    cancel_gen: u64,
) -> Option<Vec<(String, f32)>> {
    let guard = slot().lock().ok()?;
    let engine = guard.as_ref()?;
    engine.beam_search(roman, beam_size, max_results, cancel_gen)
}

pub fn score_candidates_global(
    roman: &str,
    candidates: &[&str],
    cancel_gen: u64,
) -> Option<Vec<f32>> {
    let guard = slot().lock().ok()?;
    let engine = guard.as_ref()?;
    engine.score_candidates(roman, candidates, cancel_gen)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn simd_dot_i8_matches_scalar() {
        let mut seed = 12345u32;
        let mut next = || {
            seed = seed.wrapping_mul(1664525).wrapping_add(1013904223);
            (seed >> 24) as u8
        };
        for n in [1usize, 7, 15, 16, 32, 48, 192, 256, 576] {
            let w: Vec<i8> = (0..n).map(|_| next() as i8).collect();
            let x: Vec<i8> = (0..n).map(|_| (next() as i8).max(-127)).collect();
            assert_eq!(dot_i8(&w, &x), dot_i8_scalar(&w, &x), "mismatch for n={n}");
        }
    }

    #[test]
    fn packed_int4_dot_matches_unpacked_reference() {
        for n in [1usize, 5, 16, 192, 576] {
            let mut nibbles = Vec::with_capacity(n);
            for i in 0..n {
                // Cycles through full signed 4-bit range [-8..7]
                nibbles.push(((i % 16) as i8) - 8);
            }
            let mut packed = vec![0u8; (n + 1) / 2];
            for i in 0..n {
                let u = (nibbles[i] & 0x0F) as u8;
                if (i & 1) == 0 {
                    packed[i >> 1] |= u;
                } else {
                    packed[i >> 1] |= u << 4;
                }
            }
            let x: Vec<i8> = (0..n).map(|i| (((i * 17) % 251) as i32 - 125) as i8).collect();
            let expected: i32 = nibbles
                .iter()
                .zip(&x)
                .map(|(&w, &a)| w as i32 * a as i32)
                .sum();
            assert_eq!(dot_i4_packed(&packed, &x), expected, "int4 mismatch n={n}");
        }
    }

    #[test]
    fn cancellation_generation_increments_and_detects_stale() {
        let g1 = current_generation();
        assert!(!is_cancelled(g1));
        assert!(!is_cancelled(0)); // 0 disables cancellation check
        let g2 = cancel_all();
        assert!(g2 > g1);
        assert!(is_cancelled(g1));
        assert!(!is_cancelled(g2));
    }

    #[test]
    fn real_v5_tiny_model_if_present_in_env() {
        let Ok(dir) = std::env::var("AKSHAR_TEST_V5_TINY_DIR") else {
            return;
        };
        let root = Path::new(&dir);
        let engine = LoadedNeuralEngine::load_from_paths(
            &root.join("s2s.tlmw"),
            &root.join("model.meta"),
        )
        .expect("v5_tiny load should succeed");
        let gen = current_generation();
        let cands = engine
            .beam_search("namaste", 3, 3, gen)
            .expect("beam should succeed");
        assert!(!cands.is_empty());
        assert_eq!(cands[0].0, "नमस्ते");
        // Stale generation aborts immediately.
        let stale_gen = gen.saturating_sub(1).max(1);
        if stale_gen != gen {
            assert!(engine.beam_search("kathmandu", 3, 3, stale_gen).is_none());
        }
    }
}

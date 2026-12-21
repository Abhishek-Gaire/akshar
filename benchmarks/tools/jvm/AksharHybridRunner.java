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
 */

// Benchmark driver for benchmarks/reports/nikit-vs-akshar.md (not part of any shipped build).
// Compile against the :core:nepali-linguistics JVM jar plus kotlin-stdlib:
//   javac -cp nepali-linguistics-jvm.jar:kotlin-stdlib.jar -d out AksharHybridRunner.java
import org.akshar.linguistics.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * Akshar KMP JVM driver for the Nikit feasibility study (v2).
 *
 * Words mode writes one TSV row per input:  roman \t latency_ms \t flags \t conf \t freq \t cand1..cand5
 * where flags is V (top-1 verbatim), L (top-1 Devanagari attested in the Akshar lexicon) or '-',
 * conf is the top-1 softmax confidence and freq its lexicon frequency (0 when unattested).
 *
 * Sentence mode reproduces AksharBenchmarkCli tokenization (leading/trailing punctuation kept,
 * previous/previous-previous Nepali context). With --neural <tsv>, Architecture D gating is applied
 * per token: Akshar's top-1 is kept when it is verbatim (English/bypass) or a dictionary-attested
 * reading with confidence >= --gate-conf (default 0); otherwise the neural top-1 for that token is used.
 *
 * Usage:
 *   java AksharHybridRunner --akd <akd> --en <tsv> [--enhanced] [--no-english] [--grammar] [--danda]
 *        [--words in.txt --words-out out.tsv] [--sents in.txt --sents-out out.txt]
 *        [--dump-tokens tokens.txt] [--neural v5tiny_tokens.tsv]
 */
public class AksharHybridRunner {
    static final Pattern LEAD = Pattern.compile("^[^A-Za-z0-9@#]+");
    static final Pattern TRAIL = Pattern.compile("[^A-Za-z0-9]+$");

    static double pct(List<Double> v, double p) {
        if (v.isEmpty()) return 0;
        List<Double> s = new ArrayList<>(v);
        Collections.sort(s);
        int idx = Math.min(s.size() - 1, (int) Math.round((p / 100.0) * (s.size() - 1)));
        return s.get(idx);
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> o = new HashMap<>();
        Set<String> flags = new HashSet<>();
        // flags without values are listed below; everything else is "--key value"
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            if (a.equals("--enhanced") || a.equals("--no-english") || a.equals("--grammar") || a.equals("--danda")) {
                flags.add(a);
            } else {
                o.put(a, args[++i]);
            }
        }
        boolean enhanced = flags.contains("--enhanced");
        boolean useEnglish = !flags.contains("--no-english");
        boolean grammar = flags.contains("--grammar");
        boolean danda = flags.contains("--danda");
        double gateConf = Double.parseDouble(o.getOrDefault("--gate-conf", "0"));

        long t0 = System.nanoTime();
        NepaliCoreLexicon core = (NepaliCoreLexicon) NepaliCoreLexicon.Companion.getClass()
            .getMethod("default").invoke(NepaliCoreLexicon.Companion);
        NepaliCoreLexicon lex = AksharDictionaryLoader.INSTANCE.loadNepaliBinaryLexicon(
            Files.readAllBytes(Path.of(o.get("--akd"))), core, true);
        EnglishWordEngine eng = useEnglish
            ? EnglishWordEngine.Companion.fromTsv(Files.readString(Path.of(o.get("--en")), StandardCharsets.UTF_8), "")
            : null;
        TransliterationEnhancementConfig cfg = enhanced
            ? TransliterationEnhancementConfig.Companion.getARCHITECTURE_A()
            : TransliterationEnhancementConfig.Companion.getDISABLED();
        RomanizedNepaliTransliterator tr = new RomanizedNepaliTransliterator(lex, eng, cfg);
        tr.transliterate("namaste", null, 5, null, false, eng, null);
        double coldMs = (System.nanoTime() - t0) / 1e6;
        for (int i = 0; i < 200; i++) {
            tr.transliterate("kathmandu", null, 6, null, false, eng, null);
            tr.transliterate("pariskrit", null, 6, null, false, eng, null);
            tr.transliterate("rajnitile", null, 6, null, false, eng, null);
        }

        Map<String, String> neural = new HashMap<>();
        if (o.containsKey("--neural")) {
            for (String ln : Files.readAllLines(Path.of(o.get("--neural")), StandardCharsets.UTF_8)) {
                String[] p = ln.split("\t");
                if (p.length >= 2 && !p[1].isEmpty()) neural.put(p[0], p[1]);
            }
        }

        if (o.containsKey("--words")) {
            List<String> words = Files.readAllLines(Path.of(o.get("--words")), StandardCharsets.UTF_8);
            List<Double> lats = new ArrayList<>();
            List<String> out = new ArrayList<>();
            int gated = 0;
            for (String w : words) {
                long s0 = System.nanoTime();
                List<TransliterationCandidate> c = tr.transliterate(w, null, 6, null, false, eng, null);
                double dt = (System.nanoTime() - s0) / 1e6;
                lats.add(dt);
                StringBuilder sb = new StringBuilder(w).append('\t').append(String.format(Locale.ROOT, "%.5f", dt)).append('\t');
                String f = "-";
                double conf = 0; int freq = 0;
                if (!c.isEmpty()) {
                    TransliterationCandidate top = c.get(0);
                    conf = top.getConfidence();
                    if (top.isVerbatim()) f = "V";
                    else if (lex.contains(top.getText())) { f = "L"; freq = lex.frequencyOf(top.getText()); }
                }
                if (f.equals("-") || (f.equals("L") && conf < gateConf)) gated++;
                sb.append(f).append('\t').append(String.format(Locale.ROOT, "%.5f", conf)).append('\t').append(freq);
                int added = 0;
                for (TransliterationCandidate x : c) {
                    if (!useEnglish && x.isVerbatim()) continue;
                    sb.append('\t').append(x.getText());
                    if (++added >= 5) break;
                }
                out.add(sb.toString());
            }
            Files.write(Path.of(o.get("--words-out")), out, StandardCharsets.UTF_8);
            double mean = lats.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            System.err.printf(Locale.ROOT,
                "WORDS enhanced=%s english=%s cold_ms=%.1f n=%d p50=%.3f p95=%.3f p99=%.3f mean=%.3f low_conf_gate(conf<%.2f)=%d (%.2f%%)%n",
                enhanced, useEnglish, coldMs, words.size(), pct(lats, 50), pct(lats, 95), pct(lats, 99), mean,
                gateConf, gated, 100.0 * gated / Math.max(1, words.size()));
        }

        if (o.containsKey("--sents")) {
            List<String> sents = Files.readAllLines(Path.of(o.get("--sents")), StandardCharsets.UTF_8);
            List<String> sentOut = new ArrayList<>();
            Set<String> tokens = new LinkedHashSet<>();
            int nTok = 0, nGated = 0, nNeuralUsed = 0;
            for (String sent : sents) {
                String[] raw = sent.trim().split("\\s+");
                List<String> committed = new ArrayList<>();
                List<String> cores = new ArrayList<>();
                String prev = null, prevPrev = null;
                for (String r : raw) {
                    if (r.isEmpty()) continue;
                    Matcher lm = LEAD.matcher(r);
                    String lead = lm.find() ? lm.group() : "";
                    String rest = r.substring(lead.length());
                    Matcher tm = TRAIL.matcher(rest);
                    String trail = tm.find() ? tm.group() : "";
                    String coreTok = rest.substring(0, rest.length() - trail.length());
                    cores.add(coreTok);
                    if (coreTok.isEmpty()) {
                        committed.add(danda ? r.replace(".", "\u0964") : r);
                        prev = null; prevPrev = null;
                        continue;
                    }
                    tokens.add(coreTok);
                    nTok++;
                    List<TransliterationCandidate> c = tr.transliterate(coreTok, prev, 5, null, false, eng, prevPrev);
                    String pick = coreTok;
                    boolean lowConf = true;
                    for (TransliterationCandidate x : c) {
                        if (!useEnglish && x.isVerbatim()) continue;
                        pick = x.getText();
                        lowConf = !(x.isVerbatim() || (lex.contains(x.getText()) && x.getConfidence() >= gateConf));
                        break;
                    }
                    if (lowConf) {
                        nGated++;
                        String n = neural.get(coreTok);
                        if (n != null) { pick = n; nNeuralUsed++; }
                    }
                    // Nepalipi punctuation policy: '.' becomes danda except immediately after a digit.
                    boolean afterDigit = !coreTok.isEmpty() && Character.isDigit(coreTok.charAt(coreTok.length() - 1));
                    String mappedTrail = danda && !afterDigit ? trail.replace(".", "\u0964") : trail;
                    committed.add(lead + pick + mappedTrail);
                    if (DevanagariUnicodeComposer.INSTANCE.containsDevanagari(pick)) {
                        prevPrev = prev; prev = pick;
                    } else if (!pick.isEmpty() && pick.chars().allMatch(ch -> (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z'))) {
                        prevPrev = null; prev = pick;
                    } else {
                        prevPrev = null; prev = null;
                    }
                }
                String line;
                if (grammar) {
                    List<NepaliGrammarPostProcessor.TokenSpan> spans = new ArrayList<>();
                    for (int i = 0; i < committed.size(); i++) {
                        if (i > 0) spans.add(new NepaliGrammarPostProcessor.TokenSpan(" ", " ", false));
                        boolean isWord = !cores.get(i).isEmpty() && DevanagariUnicodeComposer.INSTANCE.containsDevanagari(committed.get(i));
                        spans.add(new NepaliGrammarPostProcessor.TokenSpan(cores.get(i), committed.get(i), isWord));
                    }
                    line = NepaliGrammarPostProcessor.INSTANCE.postProcess(spans, lex, false);
                } else {
                    line = String.join(" ", committed);
                }
                sentOut.add(line);
            }
            if (o.containsKey("--sents-out")) Files.write(Path.of(o.get("--sents-out")), sentOut, StandardCharsets.UTF_8);
            if (o.containsKey("--dump-tokens")) Files.write(Path.of(o.get("--dump-tokens")), tokens, StandardCharsets.UTF_8);
            System.err.printf(Locale.ROOT,
                "SENTS enhanced=%s grammar=%s gate_conf=%.2f n=%d tokens=%d low_conf=%d (%.2f%%) neural_used=%d%n",
                enhanced, grammar, gateConf, sents.size(), nTok, nGated, 100.0 * nGated / Math.max(1, nTok), nNeuralUsed);
        }
    }
}

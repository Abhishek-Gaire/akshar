/*
 * Copyright (C) 2025 The FlorisBoard Contributors
 * Modified 2026 by The Akshar Contributors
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

mod neural_fallback;

use dummy;
use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jdouble, jdoubleArray, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

#[no_mangle]
pub extern "system" fn Java_org_florisboard_libnative_TestKt_dummyAdd(
    _env: JNIEnv,
    _class: JClass,
    a: jint,
    b: jint,
) -> jint {
    dummy::addnumbers(a, b)
}

#[no_mangle]
pub extern "system" fn Java_org_florisboard_libnative_AksharNeuralBridge_nativeLoadModel(
    mut env: JNIEnv,
    _class: JClass,
    weights_path: JString,
    meta_path: JString,
) -> jboolean {
    let Ok(w_path) = env.get_string(&weights_path) else {
        return JNI_FALSE;
    };
    let Ok(m_path) = env.get_string(&meta_path) else {
        return JNI_FALSE;
    };
    match neural_fallback::load_global(w_path.to_string_lossy().as_ref(), m_path.to_string_lossy().as_ref()) {
        Ok(()) => JNI_TRUE,
        Err(_) => JNI_FALSE,
    }
}

#[no_mangle]
pub extern "system" fn Java_org_florisboard_libnative_AksharNeuralBridge_nativeUnloadModel(
    _env: JNIEnv,
    _class: JClass,
) {
    neural_fallback::unload_global();
}

#[no_mangle]
pub extern "system" fn Java_org_florisboard_libnative_AksharNeuralBridge_nativeIsModelLoaded(
    _env: JNIEnv,
    _class: JClass,
) -> jboolean {
    if neural_fallback::is_loaded_global() {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_org_florisboard_libnative_AksharNeuralBridge_nativeModelMemoryBytes(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    neural_fallback::memory_bytes_global() as jlong
}

#[no_mangle]
pub extern "system" fn Java_org_florisboard_libnative_AksharNeuralBridge_nativeCancelAll(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    neural_fallback::cancel_all() as jlong
}

#[no_mangle]
pub extern "system" fn Java_org_florisboard_libnative_AksharNeuralBridge_nativeCurrentGeneration(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    neural_fallback::current_generation() as jlong
}

#[no_mangle]
pub extern "system" fn Java_org_florisboard_libnative_AksharNeuralBridge_nativeBeamSearch(
    mut env: JNIEnv,
    _class: JClass,
    roman: JString,
    beam_size: jint,
    max_results: jint,
    cancel_gen: jlong,
) -> jstring {
    let Ok(r_str) = env.get_string(&roman) else {
        return std::ptr::null_mut();
    };
    let res = neural_fallback::beam_search_global(
        r_str.to_string_lossy().as_ref(),
        beam_size.max(1) as usize,
        max_results.max(1) as usize,
        cancel_gen.max(0) as u64,
    );
    let encoded = match res {
        Some(list) => {
            let mut buf = String::new();
            for (idx, (word, lp)) in list.iter().enumerate() {
                if idx > 0 {
                    buf.push('\n');
                }
                buf.push_str(word);
                buf.push('\t');
                buf.push_str(&format!("{lp:.6}"));
            }
            buf
        }
        None => String::new(),
    };
    match env.new_string(encoded) {
        Ok(s) => s.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_org_florisboard_libnative_AksharNeuralBridge_nativeScoreCandidates(
    mut env: JNIEnv,
    _class: JClass,
    roman: JString,
    candidates_newline: JString,
    cancel_gen: jlong,
) -> jdoubleArray {
    let Ok(r_str) = env.get_string(&roman) else {
        return std::ptr::null_mut();
    };
    let Ok(c_str) = env.get_string(&candidates_newline) else {
        return std::ptr::null_mut();
    };
    let c_owned = c_str.to_string_lossy().into_owned();
    let cands: Vec<&str> = if c_owned.is_empty() {
        Vec::new()
    } else {
        c_owned.split('\n').collect()
    };
    let scores = neural_fallback::score_candidates_global(
        r_str.to_string_lossy().as_ref(),
        &cands,
        cancel_gen.max(0) as u64,
    );
    let out_vec: Vec<jdouble> = match scores {
        Some(v) => v.into_iter().map(|f| f as jdouble).collect(),
        None => Vec::new(),
    };
    let Ok(arr) = env.new_double_array(out_vec.len() as i32) else {
        return std::ptr::null_mut();
    };
    if !out_vec.is_empty() && env.set_double_array_region(&arr, 0, &out_vec).is_err() {
        return std::ptr::null_mut();
    }
    arr.into_raw()
}

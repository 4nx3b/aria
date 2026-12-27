//! JNI entry points bridging Kotlin/Compose UI to Aria's native Rust core.

mod dsp;
mod palette;

use dsp::{AudioDspEngine, SharedDspParams, NUM_EQ_BANDS};
use jni::objects::{JByteBuffer, JClass, JFloatArray, JIntArray};
use jni::sys::{jboolean, jfloat, jint, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use std::slice;
use std::sync::atomic::Ordering;
use std::sync::Mutex;

static PARAMS: SharedDspParams = SharedDspParams::new();
static ENGINE: Mutex<AudioDspEngine> = Mutex::new(AudioDspEngine::new());

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeSetDspParams(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
    band_levels_mb: JIntArray,
    bass_boost: jint,
    virtualizer: jint,
    norm_gain_mb: jint,
) {
    PARAMS.enabled.store(enabled == JNI_TRUE, Ordering::Relaxed);
    let mut buf = [0_i32; NUM_EQ_BANDS];
    if env.get_int_array_region(&band_levels_mb, 0, &mut buf).is_ok() {
        for i in 0..NUM_EQ_BANDS {
            PARAMS.bands_mb[i].store(buf[i].clamp(-1500, 1500), Ordering::Relaxed);
        }
    }
    PARAMS.bass_boost.store(bass_boost.clamp(0, 1000), Ordering::Relaxed);
    PARAMS.virtualizer.store(virtualizer.clamp(0, 1000), Ordering::Relaxed);
    PARAMS.norm_gain_mb.store(norm_gain_mb.clamp(-600, 600), Ordering::Relaxed);
    PARAMS.dirty.store(true, Ordering::Release);
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeSetReverb(
    _env: JNIEnv,
    _class: JClass,
    reverb: jint,
) {
    PARAMS.reverb.store(reverb.clamp(0, 1000), Ordering::Relaxed);
    PARAMS.dirty.store(true, Ordering::Release);
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeResetDsp(
    _env: JNIEnv,
    _class: JClass,
) {
    if let Ok(mut eng) = ENGINE.lock() {
        eng.reset_states();
    }
}

/// Zero-copy in-place 16-bit PCM processing over a DirectByteBuffer.
#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeProcessPcm16(
    env: JNIEnv,
    _class: JClass,
    buffer: JByteBuffer,
    byte_length: jint,
    sample_rate: jint,
    channels: jint,
) {
    if byte_length <= 0 {
        return;
    }
    let ptr = match env.get_direct_buffer_address(&buffer) {
        Ok(p) if !p.is_null() => p,
        _ => return,
    };
    let cap = match env.get_direct_buffer_capacity(&buffer) {
        Ok(c) => c,
        Err(_) => return,
    };
    let len = (byte_length as usize).min(cap);
    let sample_count = len / 2;
    if sample_count == 0 {
        return;
    }
    // SAFETY: Caller supplies a valid native-order DirectByteBuffer held alive for the JNI call.
    let samples: &mut [i16] = unsafe {
        let raw_bytes = slice::from_raw_parts_mut(ptr, len);
        let (_, s, _) = raw_bytes.align_to_mut::<i16>();
        s
    };
    if let Ok(mut eng) = ENGINE.try_lock() {
        eng.process_pcm16_in_place(samples, sample_rate.max(8000) as u32, channels.max(1) as usize, &PARAMS);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeGetRms(
    _env: JNIEnv,
    _class: JClass,
) -> jfloat {
    f32::from_bits(PARAMS.rms_bits.load(Ordering::Relaxed) as u32)
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeGetPeak(
    _env: JNIEnv,
    _class: JClass,
) -> jfloat {
    f32::from_bits(PARAMS.peak_bits.load(Ordering::Relaxed) as u32)
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeEvaluateEqCurve(
    env: JNIEnv,
    _class: JClass,
    band_levels_mb: JIntArray,
    bass_boost: jint,
    sample_rate: jint,
    out_db: JFloatArray,
) {
    let mut bands = [0_i32; NUM_EQ_BANDS];
    let _ = env.get_int_array_region(&band_levels_mb, 0, &mut bands);
    let out_len = match env.get_array_length(&out_db) {
        Ok(l) if l > 0 && l <= 256 => l as usize,
        _ => return,
    };
    let mut tmp = vec![0.0_f32; out_len];
    AudioDspEngine::evaluate_response_db(&bands, bass_boost, sample_rate.max(8000) as f32, &mut tmp);
    let _ = env.set_float_array_region(&out_db, 0, &tmp);
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeComputeSpectrum(
    env: JNIEnv,
    _class: JClass,
    out_bins: JFloatArray,
) {
    let len = match env.get_array_length(&out_bins) {
        Ok(l) if l > 0 && l <= 32 => l as usize,
        _ => return,
    };
    let mut tmp = [0.0_f32; 32];
    if let Ok(eng) = ENGINE.try_lock() {
        eng.compute_spectrum(&mut tmp[..len]);
    }
    let _ = env.set_float_array_region(&out_bins, 0, &tmp[..len]);
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeExtractPalette(
    env: JNIEnv,
    _class: JClass,
    argb_pixels: JIntArray,
    out_palette: JIntArray,
) -> jboolean {
    let len = match env.get_array_length(&argb_pixels) {
        Ok(l) if l > 0 && l <= 65536 => l as usize,
        _ => return JNI_FALSE,
    };
    let mut pixels = vec![0_i32; len];
    if env.get_int_array_region(&argb_pixels, 0, &mut pixels).is_err() {
        return JNI_FALSE;
    }
    let result = palette::extract_artwork_palette(&pixels);
    if env.set_int_array_region(&out_palette, 0, &result).is_ok() {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

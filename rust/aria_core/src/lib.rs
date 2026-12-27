//! JNI entry points bridging Kotlin/Compose UI to Aria's native Rust core.

mod dsp;
mod palette;

use dsp::{AudioDspEngine, SharedDspParams, MAX_EQ_BANDS, NUM_EQ_BANDS};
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
    PARAMS.band_count.store(NUM_EQ_BANDS as i32, Ordering::Relaxed);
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
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeSetDspExtendedParams(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
    band_count: jint,
    band_levels_mb: JIntArray,
    bass_boost: jint,
    virtualizer: jint,
    reverb: jint,
    norm_gain_mb: jint,
    bit_perfect: jboolean,
    crossfeed_mode: jint,
    crossfeed_angle_deg: jint,
) {
    let clamped_bands = if band_count >= 10 { MAX_EQ_BANDS } else { NUM_EQ_BANDS };
    PARAMS.enabled.store(enabled == JNI_TRUE, Ordering::Relaxed);
    PARAMS.bit_perfect.store(bit_perfect == JNI_TRUE, Ordering::Relaxed);
    PARAMS.band_count.store(clamped_bands as i32, Ordering::Relaxed);
    let arr_len = match env.get_array_length(&band_levels_mb) {
        Ok(l) if l > 0 => (l as usize).min(clamped_bands),
        _ => 0,
    };
    let mut buf = [0_i32; MAX_EQ_BANDS];
    if arr_len > 0 {
        let _ = env.get_int_array_region(&band_levels_mb, 0, &mut buf[..arr_len]);
    }
    for i in 0..MAX_EQ_BANDS {
        let v = if i < clamped_bands { buf[i].clamp(-1500, 1500) } else { 0 };
        PARAMS.bands_mb[i].store(v, Ordering::Relaxed);
    }
    PARAMS.bass_boost.store(bass_boost.clamp(0, 1000), Ordering::Relaxed);
    PARAMS.virtualizer.store(virtualizer.clamp(0, 1000), Ordering::Relaxed);
    PARAMS.reverb.store(reverb.clamp(0, 1000), Ordering::Relaxed);
    PARAMS.norm_gain_mb.store(norm_gain_mb.clamp(-600, 600), Ordering::Relaxed);
    PARAMS.crossfeed_mode.store(crossfeed_mode.clamp(0, 4), Ordering::Relaxed);
    PARAMS.crossfeed_angle_deg.store(crossfeed_angle_deg.clamp(30, 180), Ordering::Relaxed);
    PARAMS.dirty.store(true, Ordering::Release);
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeSetAutoMixLpf(
    _env: JNIEnv,
    _class: JClass,
    cutoff_hz: jint,
) {
    let clamped = if cutoff_hz <= 0 { 0 } else { cutoff_hz.clamp(150, 20000) };
    PARAMS.automix_lpf_hz.store(clamped, Ordering::Relaxed);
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
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeEvaluateEqCurveEx(
    env: JNIEnv,
    _class: JClass,
    band_count: jint,
    band_levels_mb: JIntArray,
    bass_boost: jint,
    sample_rate: jint,
    out_db: JFloatArray,
) {
    let clamped_count = if band_count >= 10 { MAX_EQ_BANDS } else { NUM_EQ_BANDS };
    let mut bands = [0_i32; MAX_EQ_BANDS];
    let in_len = match env.get_array_length(&band_levels_mb) {
        Ok(l) if l > 0 => (l as usize).min(clamped_count),
        _ => 0,
    };
    if in_len > 0 {
        let _ = env.get_int_array_region(&band_levels_mb, 0, &mut bands[..in_len]);
    }
    let out_len = match env.get_array_length(&out_db) {
        Ok(l) if l > 0 && l <= 256 => l as usize,
        _ => return,
    };
    let mut tmp = vec![0.0_f32; out_len];
    AudioDspEngine::evaluate_response_db_ex(
        clamped_count,
        &bands,
        bass_boost.clamp(0, 1000),
        sample_rate.max(8000) as f32,
        &mut tmp,
    );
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
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeComputeSpectrogramColumn(
    env: JNIEnv,
    _class: JClass,
    samples: JFloatArray,
    out_db: JFloatArray,
) -> jboolean {
    let in_len = match env.get_array_length(&samples) {
        Ok(l) if l > 0 && l <= 1024 => l as usize,
        _ => return JNI_FALSE,
    };
    let out_len = match env.get_array_length(&out_db) {
        Ok(l) if l > 0 && l <= 512 => l as usize,
        _ => return JNI_FALSE,
    };
    let mut pcm = [0.0_f32; 1024];
    if env.get_float_array_region(&samples, 0, &mut pcm[..in_len]).is_err() {
        return JNI_FALSE;
    }
    let mut cols = [0.0_f32; 512];
    AudioDspEngine::compute_spectrogram_column(&pcm[..in_len], &mut cols[..out_len]);
    if env.set_float_array_region(&out_db, 0, &cols[..out_len]).is_ok() {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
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

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeSetProFx(
    _env: JNIEnv,
    _class: JClass,
    eight_d_speed: jint,
    stage_width_pct: jint,
    tube_warmth: jint,
    comp_amount: jint,
) {
    PARAMS.eight_d_speed.store(eight_d_speed.clamp(0, 1000), Ordering::Relaxed);
    PARAMS.stage_width_pct.store(stage_width_pct.clamp(0, 200), Ordering::Relaxed);
    PARAMS.tube_warmth.store(tube_warmth.clamp(0, 1000), Ordering::Relaxed);
    PARAMS.comp_amount.store(comp_amount.clamp(0, 1000), Ordering::Relaxed);
    PARAMS.dirty.store(true, Ordering::Release);
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeSetParametricEq(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
    preamp_cb: jint,
    count: jint,
    types: JIntArray,
    freqs: JIntArray,
    gains_cb: JIntArray,
    q_x100: JIntArray,
) {
    let n = (count.max(0) as usize).min(MAX_EQ_BANDS);
    PARAMS.peq_enabled.store(enabled == JNI_TRUE && n > 0, Ordering::Relaxed);
    PARAMS.peq_preamp_cb.store(preamp_cb.clamp(-180, 120), Ordering::Relaxed);
    PARAMS.peq_count.store(n as i32, Ordering::Relaxed);
    if n > 0 {
        let mut t_buf = [0_i32; MAX_EQ_BANDS];
        let mut f_buf = [1000_i32; MAX_EQ_BANDS];
        let mut g_buf = [0_i32; MAX_EQ_BANDS];
        let mut q_buf = [100_i32; MAX_EQ_BANDS];
        let _ = env.get_int_array_region(&types, 0, &mut t_buf[..n]);
        let _ = env.get_int_array_region(&freqs, 0, &mut f_buf[..n]);
        let _ = env.get_int_array_region(&gains_cb, 0, &mut g_buf[..n]);
        let _ = env.get_int_array_region(&q_x100, 0, &mut q_buf[..n]);
        for i in 0..n {
            PARAMS.peq_type[i].store(t_buf[i].clamp(0, 2), Ordering::Relaxed);
            PARAMS.peq_freq[i].store(f_buf[i].clamp(20, 20000), Ordering::Relaxed);
            PARAMS.peq_gain_cb[i].store(g_buf[i].clamp(-180, 180), Ordering::Relaxed);
            PARAMS.peq_q_x100[i].store(q_buf[i].clamp(10, 2000), Ordering::Relaxed);
        }
    }
    PARAMS.dirty.store(true, Ordering::Release);
}

#[no_mangle]
pub extern "system" fn Java_com_aria_music_nativecore_RustCore_nativeGetStereoMeters(
    env: JNIEnv,
    _class: JClass,
    out_meters: JFloatArray,
) -> jboolean {
    let len = match env.get_array_length(&out_meters) {
        Ok(l) if l >= 4 => 4,
        _ => return JNI_FALSE,
    };
    let vals = [
        f32::from_bits(PARAMS.rms_l_bits.load(Ordering::Relaxed) as u32),
        f32::from_bits(PARAMS.rms_r_bits.load(Ordering::Relaxed) as u32),
        f32::from_bits(PARAMS.peak_l_bits.load(Ordering::Relaxed) as u32),
        f32::from_bits(PARAMS.peak_r_bits.load(Ordering::Relaxed) as u32),
    ];
    if env.set_float_array_region(&out_meters, 0, &vals[..len]).is_ok() {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

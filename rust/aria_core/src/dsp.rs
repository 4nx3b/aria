//! Lock-free, zero-allocation real-time audio DSP engine for Aria.
//! - 5-band or 10-band RBJ biquad equalizer (Direct Form II Transposed)
//! - Harmonic bass boost shelf (85 Hz)
//! - Mid/Side stereo spatializer with tight mono sub-bass (<180 Hz crossover)
//! - BS.2B Bauer stereo crossfeed (Speaker Angle, Default, Chu Moy, Jan Meier)
//! - Schroeder room reverb (zero-alloc .bss comb/allpass bank)
//! - AutoMix DJ-style one-pole low-pass sweep
//! - Bit-Perfect bypass mode (zero sample modification, read-only metering)
//! - Smooth loudness normalization gain ramping (click-free)
//! - Soft-knee tanh limiter to prevent digital clipping
//! - Exact cascaded biquad frequency response curve evaluation (for UI Canvas)
//! - Zero-allocation radix-2 FFT spectrum estimator, RMS/peak meters & 1024-pt Spek spectrogram column

use std::f32::consts::PI;
use std::sync::atomic::{AtomicBool, AtomicI32, Ordering};

pub const NUM_EQ_BANDS: usize = 5;
pub const MAX_EQ_BANDS: usize = 10;
pub const BAND_FREQS_HZ: [f32; NUM_EQ_BANDS] = [60.0, 230.0, 910.0, 3600.0, 14000.0];
pub const BAND10_FREQS_HZ: [f32; MAX_EQ_BANDS] = [
    31.25, 62.5, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0,
];
const MAX_CHANNELS: usize = 2;
const FFT_SIZE: usize = 256;
const SPEC_FFT_SIZE: usize = 1024;
const MAX_CROSSFEED_DELAY: usize = 96; // Supports up to 192 kHz * 500 us
// Classic Freeverb-inspired mutually prime comb/allpass delay lengths (~44.1-48 kHz)
// Stored in .bss (zero APK size impact, zero heap allocations).
const COMB0: usize = 1116;
const COMB1: usize = 1188;
const COMB2: usize = 1277;
const COMB3: usize = 1356;
const AP0: usize = 556;
const AP1: usize = 441;

/// Lock-free atomic parameters updated from Kotlin UI thread in nanoseconds.
pub struct SharedDspParams {
    pub enabled: AtomicBool,
    pub bit_perfect: AtomicBool,
    pub band_count: AtomicI32,               // 5 or 10
    pub bands_mb: [AtomicI32; MAX_EQ_BANDS], // millibels (-1500..+1500)
    pub bass_boost: AtomicI32,               // 0..1000
    pub virtualizer: AtomicI32,              // 0..1000
    pub reverb: AtomicI32,                   // 0..1000 (room warmth wet mix)
    pub crossfeed_mode: AtomicI32,           // 0=Off, 1=Speaker, 2=BS.2B, 3=Chu Moy, 4=Jan Meier
    pub crossfeed_angle_deg: AtomicI32,      // 30..180 deg for Speaker mode
    pub automix_lpf_hz: AtomicI32,           // 0=bypass, else 150..20000 Hz
    pub norm_gain_mb: AtomicI32,             // -600..+600 millibels
    // Sora Wave 2: Pro Audio Lab parameters (all lock-free atomics)
    pub eight_d_speed: AtomicI32,            // 0=Off, else 1..1000 (orbit speed)
    pub stage_width_pct: AtomicI32,          // 0=mono, 100=neutral, 200=wide
    pub tube_warmth: AtomicI32,              // 0..1000 soft asymmetric saturation
    pub comp_amount: AtomicI32,              // 0..1000 gentle RMS bus compressor
    pub peq_enabled: AtomicBool,
    pub peq_preamp_cb: AtomicI32,            // -180..+120 centibels (-18..+12 dB)
    pub peq_count: AtomicI32,                // 0..10
    pub peq_type: [AtomicI32; MAX_EQ_BANDS], // 0=PK, 1=LSC, 2=HSC
    pub peq_freq: [AtomicI32; MAX_EQ_BANDS], // 20..20000 Hz
    pub peq_gain_cb: [AtomicI32; MAX_EQ_BANDS], // -180..+180 centibels
    pub peq_q_x100: [AtomicI32; MAX_EQ_BANDS],  // 10..2000 (Q * 100)
    pub rms_bits: AtomicI32,                 // f32 bits of latest smoothed RMS (0..1)
    pub peak_bits: AtomicI32,                // f32 bits of latest smoothed peak (0..1)
    pub rms_l_bits: AtomicI32,
    pub rms_r_bits: AtomicI32,
    pub peak_l_bits: AtomicI32,
    pub peak_r_bits: AtomicI32,
    pub dirty: AtomicBool,
}

impl SharedDspParams {
    pub const fn new() -> Self {
        Self {
            enabled: AtomicBool::new(false),
            bit_perfect: AtomicBool::new(false),
            band_count: AtomicI32::new(NUM_EQ_BANDS as i32),
            bands_mb: [
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
            ],
            bass_boost: AtomicI32::new(0),
            virtualizer: AtomicI32::new(0),
            reverb: AtomicI32::new(0),
            crossfeed_mode: AtomicI32::new(0),
            crossfeed_angle_deg: AtomicI32::new(60),
            automix_lpf_hz: AtomicI32::new(0),
            norm_gain_mb: AtomicI32::new(0),
            eight_d_speed: AtomicI32::new(0),
            stage_width_pct: AtomicI32::new(100),
            tube_warmth: AtomicI32::new(0),
            comp_amount: AtomicI32::new(0),
            peq_enabled: AtomicBool::new(false),
            peq_preamp_cb: AtomicI32::new(0),
            peq_count: AtomicI32::new(0),
            peq_type: [
                AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0),
                AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0),
            ],
            peq_freq: [
                AtomicI32::new(100), AtomicI32::new(250), AtomicI32::new(500), AtomicI32::new(1000), AtomicI32::new(2000),
                AtomicI32::new(4000), AtomicI32::new(6000), AtomicI32::new(8000), AtomicI32::new(12000), AtomicI32::new(16000),
            ],
            peq_gain_cb: [
                AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0),
                AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0), AtomicI32::new(0),
            ],
            peq_q_x100: [
                AtomicI32::new(100), AtomicI32::new(100), AtomicI32::new(100), AtomicI32::new(100), AtomicI32::new(100),
                AtomicI32::new(100), AtomicI32::new(100), AtomicI32::new(100), AtomicI32::new(100), AtomicI32::new(100),
            ],
            rms_bits: AtomicI32::new(0),
            peak_bits: AtomicI32::new(0),
            rms_l_bits: AtomicI32::new(0),
            rms_r_bits: AtomicI32::new(0),
            peak_l_bits: AtomicI32::new(0),
            peak_r_bits: AtomicI32::new(0),
            dirty: AtomicBool::new(true),
        }
    }
}

#[derive(Clone, Copy)]
struct BiquadCoeffs {
    b0: f32,
    b1: f32,
    b2: f32,
    a1: f32,
    a2: f32,
}

impl BiquadCoeffs {
    const fn identity() -> Self {
        Self { b0: 1.0, b1: 0.0, b2: 0.0, a1: 0.0, a2: 0.0 }
    }

    fn peaking(sample_rate: f32, freq: f32, q: f32, gain_db: f32) -> Self {
        if gain_db.abs() < 0.05 || freq >= sample_rate * 0.48 {
            return Self::identity();
        }
        let a = 10.0_f32.powf(gain_db / 40.0);
        let w0 = 2.0 * PI * freq / sample_rate;
        let cos_w0 = w0.cos();
        let alpha = w0.sin() / (2.0 * q);
        let a0 = 1.0 + alpha / a;
        Self {
            b0: (1.0 + alpha * a) / a0,
            b1: (-2.0 * cos_w0) / a0,
            b2: (1.0 - alpha * a) / a0,
            a1: (-2.0 * cos_w0) / a0,
            a2: (1.0 - alpha / a) / a0,
        }
    }

    fn low_shelf(sample_rate: f32, freq: f32, gain_db: f32) -> Self {
        if gain_db.abs() < 0.05 || freq >= sample_rate * 0.48 {
            return Self::identity();
        }
        let a = 10.0_f32.powf(gain_db / 40.0);
        let w0 = 2.0 * PI * freq / sample_rate;
        let cos_w0 = w0.cos();
        let alpha = w0.sin() / 2.0 * 2.0_f32.sqrt();
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;
        let a0 = (a + 1.0) + (a - 1.0) * cos_w0 + two_sqrt_a_alpha;
        Self {
            b0: (a * ((a + 1.0) - (a - 1.0) * cos_w0 + two_sqrt_a_alpha)) / a0,
            b1: (2.0 * a * ((a - 1.0) - (a + 1.0) * cos_w0)) / a0,
            b2: (a * ((a + 1.0) - (a - 1.0) * cos_w0 - two_sqrt_a_alpha)) / a0,
            a1: (-2.0 * ((a - 1.0) + (a + 1.0) * cos_w0)) / a0,
            a2: ((a + 1.0) + (a - 1.0) * cos_w0 - two_sqrt_a_alpha) / a0,
        }
    }

    fn high_shelf(sample_rate: f32, freq: f32, gain_db: f32) -> Self {
        if gain_db.abs() < 0.05 || freq >= sample_rate * 0.48 {
            return Self::identity();
        }
        let a = 10.0_f32.powf(gain_db / 40.0);
        let w0 = 2.0 * PI * freq / sample_rate;
        let cos_w0 = w0.cos();
        let alpha = w0.sin() / 2.0 * 2.0_f32.sqrt();
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;
        let a0 = (a + 1.0) - (a - 1.0) * cos_w0 + two_sqrt_a_alpha;
        Self {
            b0: (a * ((a + 1.0) + (a - 1.0) * cos_w0 + two_sqrt_a_alpha)) / a0,
            b1: (-2.0 * a * ((a - 1.0) + (a + 1.0) * cos_w0)) / a0,
            b2: (a * ((a + 1.0) + (a - 1.0) * cos_w0 - two_sqrt_a_alpha)) / a0,
            a1: (2.0 * ((a - 1.0) - (a + 1.0) * cos_w0)) / a0,
            a2: ((a + 1.0) - (a - 1.0) * cos_w0 - two_sqrt_a_alpha) / a0,
        }
    }

    /// Evaluates |H(e^{jw})|^2 accurately for plotting the real EQ response curve.
    fn magnitude_sq(&self, omega: f32) -> f32 {
        let cos1 = omega.cos();
        let cos2 = (2.0 * omega).cos();
        let num = self.b0 * self.b0 + self.b1 * self.b1 + self.b2 * self.b2
            + 2.0 * (self.b0 * self.b1 + self.b1 * self.b2) * cos1
            + 2.0 * self.b0 * self.b2 * cos2;
        let den = 1.0 + self.a1 * self.a1 + self.a2 * self.a2
            + 2.0 * (self.a1 + self.a1 * self.a2) * cos1
            + 2.0 * self.a2 * cos2;
        (num / den.max(1e-12)).max(1e-12)
    }
}

#[derive(Clone, Copy)]
struct BiquadState {
    z1: f32,
    z2: f32,
}

impl BiquadState {
    const fn zero() -> Self {
        Self { z1: 0.0, z2: 0.0 }
    }

    #[inline(always)]
    fn tick(&mut self, c: &BiquadCoeffs, x: f32) -> f32 {
        let y = c.b0 * x + self.z1;
        let mut z1 = c.b1 * x - c.a1 * y + self.z2;
        let mut z2 = c.b2 * x - c.a2 * y;
        // Flush denormals to avoid ARM microcode slow-paths
        if z1.abs() < 1e-24 { z1 = 0.0; }
        if z2.abs() < 1e-24 { z2 = 0.0; }
        self.z1 = z1;
        self.z2 = z2;
        y
    }
}

/// Real-time zero-alloc Schroeder reverb channel (4 damped combs + 2 all-pass).
struct ReverbChannel {
    c0: [f32; COMB0],
    c1: [f32; COMB1],
    c2: [f32; COMB2],
    c3: [f32; COMB3],
    p0: usize,
    p1: usize,
    p2: usize,
    p3: usize,
    lp0: f32,
    lp1: f32,
    lp2: f32,
    lp3: f32,
    a0: [f32; AP0],
    a1: [f32; AP1],
    ap0: usize,
    ap1: usize,
}

impl ReverbChannel {
    const fn new() -> Self {
        Self {
            c0: [0.0; COMB0],
            c1: [0.0; COMB1],
            c2: [0.0; COMB2],
            c3: [0.0; COMB3],
            p0: 0,
            p1: 0,
            p2: 0,
            p3: 0,
            lp0: 0.0,
            lp1: 0.0,
            lp2: 0.0,
            lp3: 0.0,
            a0: [0.0; AP0],
            a1: [0.0; AP1],
            ap0: 0,
            ap1: 0,
        }
    }

    fn reset(&mut self) {
        self.c0.fill(0.0);
        self.c1.fill(0.0);
        self.c2.fill(0.0);
        self.c3.fill(0.0);
        self.a0.fill(0.0);
        self.a1.fill(0.0);
        self.p0 = 0; self.p1 = 0; self.p2 = 0; self.p3 = 0;
        self.lp0 = 0.0; self.lp1 = 0.0; self.lp2 = 0.0; self.lp3 = 0.0;
        self.ap0 = 0; self.ap1 = 0;
    }

    #[inline(always)]
    fn comb_tick(buf: &mut [f32], pos: &mut usize, lp: &mut f32, input: f32, fb: f32, damp: f32) -> f32 {
        let out = buf[*pos];
        let mut store = out * (1.0 - damp) + *lp * damp;
        if store.abs() < 1e-24 { store = 0.0; }
        *lp = store;
        buf[*pos] = input + store * fb;
        *pos += 1;
        if *pos >= buf.len() { *pos = 0; }
        out
    }

    #[inline(always)]
    fn allpass_tick(buf: &mut [f32], pos: &mut usize, input: f32) -> f32 {
        let buf_out = buf[*pos];
        let out = -input + buf_out;
        let mut next = input + buf_out * 0.5;
        if next.abs() < 1e-24 { next = 0.0; }
        buf[*pos] = next;
        *pos += 1;
        if *pos >= buf.len() { *pos = 0; }
        out
    }

    #[inline(always)]
    fn process(&mut self, input: f32) -> f32 {
        let x = input * 0.16; // Headroom scaling prevents comb buildup
        let sum = Self::comb_tick(&mut self.c0, &mut self.p0, &mut self.lp0, x, 0.80, 0.28)
            + Self::comb_tick(&mut self.c1, &mut self.p1, &mut self.lp1, x, 0.81, 0.28)
            + Self::comb_tick(&mut self.c2, &mut self.p2, &mut self.lp2, x, 0.79, 0.30)
            + Self::comb_tick(&mut self.c3, &mut self.p3, &mut self.lp3, x, 0.82, 0.26);
        let ap = Self::allpass_tick(&mut self.a0, &mut self.ap0, sum);
        Self::allpass_tick(&mut self.a1, &mut self.ap1, ap)
    }
}

/// Real-time DSP state owned exclusively by Media3's audio renderer thread.
pub struct AudioDspEngine {
    sample_rate: f32,
    active_band_count: usize,
    eq_coeffs: [BiquadCoeffs; MAX_EQ_BANDS],
    eq_states: [[BiquadState; MAX_EQ_BANDS]; MAX_CHANNELS],
    bass_coeffs: BiquadCoeffs,
    bass_states: [BiquadState; MAX_CHANNELS],
    reverb_l: ReverbChannel,
    reverb_r: ReverbChannel,
    reverb_wet: f32,
    // BS.2B Bauer stereo crossfeed (zero-alloc stereo delay ring + 1-pole LP)
    cf_enabled: bool,
    cf_feed: f32,
    cf_alpha: f32,
    cf_norm: f32,
    cf_delay_samples: usize,
    cf_buf_l: [f32; MAX_CROSSFEED_DELAY],
    cf_buf_r: [f32; MAX_CROSSFEED_DELAY],
    cf_pos: usize,
    cf_lp_l: f32,
    cf_lp_r: f32,
    // AutoMix 1-pole stereo low-pass sweep state
    automix_lp_l: f32,
    automix_lp_r: f32,
    side_lp_state: f32, // 1st-order LP on side channel to keep sub-bass mono (<180Hz)
    side_width: f32,
    // Sora Wave 2: PEQ, 8D Orbit, Stage Width, Tube Warmth & RMS Bus Compressor
    peq_active_count: usize,
    peq_preamp_gain: f32,
    peq_coeffs: [BiquadCoeffs; MAX_EQ_BANDS],
    peq_states: [[BiquadState; MAX_EQ_BANDS]; MAX_CHANNELS],
    eight_d_phase: f32,
    eight_d_amount: f32,
    tube_drive: f32,
    tube_dc_l: f32,
    tube_dc_r: f32,
    comp_amount: f32,
    comp_env: f32,
    target_norm_gain: f32,
    current_norm_gain: f32,
    fft_ring: [f32; FFT_SIZE],
    fft_pos: usize,
}

impl AudioDspEngine {
    pub const fn new() -> Self {
        Self {
            sample_rate: 48_000.0,
            active_band_count: NUM_EQ_BANDS,
            eq_coeffs: [BiquadCoeffs::identity(); MAX_EQ_BANDS],
            eq_states: [[BiquadState::zero(); MAX_EQ_BANDS]; MAX_CHANNELS],
            bass_coeffs: BiquadCoeffs::identity(),
            bass_states: [BiquadState::zero(); MAX_CHANNELS],
            reverb_l: ReverbChannel::new(),
            reverb_r: ReverbChannel::new(),
            reverb_wet: 0.0,
            cf_enabled: false,
            cf_feed: 0.0,
            cf_alpha: 0.1,
            cf_norm: 1.0,
            cf_delay_samples: 12,
            cf_buf_l: [0.0; MAX_CROSSFEED_DELAY],
            cf_buf_r: [0.0; MAX_CROSSFEED_DELAY],
            cf_pos: 0,
            cf_lp_l: 0.0,
            cf_lp_r: 0.0,
            automix_lp_l: 0.0,
            automix_lp_r: 0.0,
            side_lp_state: 0.0,
            side_width: 1.0,
            peq_active_count: 0,
            peq_preamp_gain: 1.0,
            peq_coeffs: [BiquadCoeffs::identity(); MAX_EQ_BANDS],
            peq_states: [[BiquadState::zero(); MAX_EQ_BANDS]; MAX_CHANNELS],
            eight_d_phase: 0.0,
            eight_d_amount: 0.0,
            tube_drive: 0.0,
            tube_dc_l: 0.0,
            tube_dc_r: 0.0,
            comp_amount: 0.0,
            comp_env: 0.0,
            target_norm_gain: 1.0,
            current_norm_gain: 1.0,
            fft_ring: [0.0; FFT_SIZE],
            fft_pos: 0,
        }
    }

    pub fn reset_states(&mut self) {
        self.eq_states = [[BiquadState::zero(); MAX_EQ_BANDS]; MAX_CHANNELS];
        self.bass_states = [BiquadState::zero(); MAX_CHANNELS];
        self.peq_states = [[BiquadState::zero(); MAX_EQ_BANDS]; MAX_CHANNELS];
        self.reverb_l.reset();
        self.reverb_r.reset();
        self.cf_buf_l = [0.0; MAX_CROSSFEED_DELAY];
        self.cf_buf_r = [0.0; MAX_CROSSFEED_DELAY];
        self.cf_pos = 0;
        self.cf_lp_l = 0.0;
        self.cf_lp_r = 0.0;
        self.automix_lp_l = 0.0;
        self.automix_lp_r = 0.0;
        self.side_lp_state = 0.0;
        self.tube_dc_l = 0.0;
        self.tube_dc_r = 0.0;
        self.comp_env = 0.0;
        self.fft_ring = [0.0; FFT_SIZE];
        self.fft_pos = 0;
    }

    fn rebuild_coeffs(&mut self, sample_rate: f32, params: &SharedDspParams) {
        self.sample_rate = sample_rate.max(8000.0);
        let count = if params.band_count.load(Ordering::Relaxed) >= 10 {
            MAX_EQ_BANDS
        } else {
            NUM_EQ_BANDS
        };
        self.active_band_count = count;
        if count == MAX_EQ_BANDS {
            for i in 0..MAX_EQ_BANDS {
                let gain_db = params.bands_mb[i].load(Ordering::Relaxed) as f32 / 100.0;
                self.eq_coeffs[i] = match i {
                    0 => BiquadCoeffs::low_shelf(self.sample_rate, BAND10_FREQS_HZ[i], gain_db),
                    9 => BiquadCoeffs::high_shelf(self.sample_rate, BAND10_FREQS_HZ[i], gain_db),
                    _ => BiquadCoeffs::peaking(self.sample_rate, BAND10_FREQS_HZ[i], 1.41, gain_db),
                };
            }
        } else {
            for i in 0..NUM_EQ_BANDS {
                let gain_db = params.bands_mb[i].load(Ordering::Relaxed) as f32 / 100.0;
                self.eq_coeffs[i] = match i {
                    0 => BiquadCoeffs::low_shelf(self.sample_rate, BAND_FREQS_HZ[i], gain_db),
                    4 => BiquadCoeffs::high_shelf(self.sample_rate, BAND_FREQS_HZ[i], gain_db),
                    _ => BiquadCoeffs::peaking(self.sample_rate, BAND_FREQS_HZ[i], 1.15, gain_db),
                };
            }
            for i in NUM_EQ_BANDS..MAX_EQ_BANDS {
                self.eq_coeffs[i] = BiquadCoeffs::identity();
            }
        }
        let bass_db = (params.bass_boost.load(Ordering::Relaxed) as f32 / 1000.0) * 8.5;
        self.bass_coeffs = BiquadCoeffs::low_shelf(self.sample_rate, 85.0, bass_db);
        let virt = (params.virtualizer.load(Ordering::Relaxed) as f32 / 1000.0).clamp(0.0, 1.0);
        let stage_pct = (params.stage_width_pct.load(Ordering::Relaxed) as f32 / 100.0).clamp(0.0, 2.0);
        self.side_width = (stage_pct + virt * 0.65).clamp(0.0, 2.2);
        self.reverb_wet = (params.reverb.load(Ordering::Relaxed) as f32 / 1000.0).clamp(0.0, 1.0) * 0.42;
        self.eight_d_amount = (params.eight_d_speed.load(Ordering::Relaxed) as f32 / 1000.0).clamp(0.0, 1.0);
        self.tube_drive = (params.tube_warmth.load(Ordering::Relaxed) as f32 / 1000.0).clamp(0.0, 1.0);
        self.comp_amount = (params.comp_amount.load(Ordering::Relaxed) as f32 / 1000.0).clamp(0.0, 1.0);

        // Sora Wave 2: True Parametric EQ (up to 10 arbitrary PK / LSC / HSC biquads)
        let peq_on = params.peq_enabled.load(Ordering::Relaxed);
        let peq_n = (params.peq_count.load(Ordering::Relaxed).max(0) as usize).min(MAX_EQ_BANDS);
        self.peq_active_count = if peq_on { peq_n } else { 0 };
        let preamp_db = (params.peq_preamp_cb.load(Ordering::Relaxed) as f32 / 10.0).clamp(-18.0, 12.0);
        self.peq_preamp_gain = if peq_on { 10.0_f32.powf(preamp_db / 20.0) } else { 1.0 };
        for i in 0..MAX_EQ_BANDS {
            if i < self.peq_active_count {
                let btype = params.peq_type[i].load(Ordering::Relaxed);
                let fc = (params.peq_freq[i].load(Ordering::Relaxed) as f32).clamp(20.0, 20_000.0);
                let gain_db = (params.peq_gain_cb[i].load(Ordering::Relaxed) as f32 / 10.0).clamp(-18.0, 18.0);
                let q = (params.peq_q_x100[i].load(Ordering::Relaxed) as f32 / 100.0).clamp(0.1, 20.0);
                self.peq_coeffs[i] = match btype {
                    1 => BiquadCoeffs::low_shelf(self.sample_rate, fc, gain_db),
                    2 => BiquadCoeffs::high_shelf(self.sample_rate, fc, gain_db),
                    _ => BiquadCoeffs::peaking(self.sample_rate, fc, q, gain_db),
                };
            } else {
                self.peq_coeffs[i] = BiquadCoeffs::identity();
            }
        }

        // BS.2B Bauer crossfeed presets matching ArchiveTune CrossfeedEffect.kt
        let cf_mode = params.crossfeed_mode.load(Ordering::Relaxed);
        let (cf_on, cutoff_hz, feed_db, delay_us) = match cf_mode {
            1 => {
                // Speaker angle (30..180 deg mapped smoothly)
                let deg = params.crossfeed_angle_deg.load(Ordering::Relaxed).clamp(30, 180) as f32;
                let t = (deg - 30.0) / 150.0; // 0 = narrow nearfield, 1 = wide
                let f_db = 4.2 + t * 8.0;     // -4.2 dB .. -12.2 dB
                let cut = 760.0 - t * 140.0;  // 760 Hz .. 620 Hz
                let d_us = 180.0 + t * 140.0; // 180 us .. 320 us
                (true, cut, f_db, d_us)
            }
            2 => (true, 700.0, 4.5, 260.0), // BS.2B Default
            3 => (true, 700.0, 6.0, 260.0), // Chu Moy
            4 => (true, 650.0, 9.5, 280.0), // Jan Meier
            _ => (false, 700.0, 0.0, 0.0),
        };
        self.cf_enabled = cf_on;
        if cf_on {
            self.cf_feed = 10.0_f32.powf(-feed_db / 20.0);
            self.cf_alpha = (2.0 * PI * cutoff_hz / self.sample_rate).clamp(0.005, 0.65);
            self.cf_norm = 1.0 / (1.0 + self.cf_feed * 0.45);
            let d = (delay_us * 1e-6 * self.sample_rate).round() as usize;
            self.cf_delay_samples = d.clamp(1, MAX_CROSSFEED_DELAY - 1);
        } else {
            self.cf_feed = 0.0;
            self.cf_norm = 1.0;
        }

        let norm_db = (params.norm_gain_mb.load(Ordering::Relaxed) as f32 / 100.0).clamp(-6.0, 6.0);
        self.target_norm_gain = 10.0_f32.powf(norm_db / 20.0);
    }

    /// Processes interleaved 16-bit PCM samples in-place with ZERO heap allocations.
    pub fn process_pcm16_in_place(
        &mut self,
        samples: &mut [i16],
        sample_rate: u32,
        channels: usize,
        params: &SharedDspParams,
    ) {
        let sr = sample_rate as f32;
        if (sr - self.sample_rate).abs() > 1.0 || params.dirty.swap(false, Ordering::AcqRel) {
            self.rebuild_coeffs(sr, params);
        }

        let bit_perfect = params.bit_perfect.load(Ordering::Relaxed);
        let eq_on = !bit_perfect && params.enabled.load(Ordering::Relaxed);
        let peq_on = !bit_perfect && self.peq_active_count > 0;
        let eight_d_on = !bit_perfect && self.eight_d_amount > 0.005;
        let tube_on = !bit_perfect && self.tube_drive > 0.005;
        let comp_on = !bit_perfect && self.comp_amount > 0.005;
        let stage_on = !bit_perfect && (self.side_width - 1.0).abs() > 0.01;
        let cf_on = !bit_perfect && self.cf_enabled;
        let lpf_hz = if bit_perfect { 0 } else { params.automix_lpf_hz.load(Ordering::Relaxed) };
        let lpf_on = (150..=19500).contains(&lpf_hz);
        let lpf_alpha = if lpf_on {
            (2.0 * PI * lpf_hz as f32 / self.sample_rate).clamp(0.01, 0.95)
        } else {
            1.0
        };
        let norm_gain_active = !bit_perfect && (
            (self.target_norm_gain - 1.0).abs() > 0.01
                || (self.current_norm_gain - 1.0).abs() > 0.01
        );
        let ch_count = channels.clamp(1, MAX_CHANNELS);

        // One-pole LP coefficient for ~180 Hz mono sub-bass crossover
        let side_alpha = (2.0 * PI * 180.0 / self.sample_rate).clamp(0.001, 0.5);
        let eight_d_inc = if eight_d_on {
            2.0 * PI * (0.05 + self.eight_d_amount * 0.40) / self.sample_rate
        } else {
            0.0
        };
        let comp_atk = (1.0 - (-1.0 / (0.010 * self.sample_rate)).exp()).clamp(0.0005, 0.2);
        let comp_rel = (1.0 - (-1.0 / (0.120 * self.sample_rate)).exp()).clamp(0.0001, 0.05);

        let mut sum_sq = 0.0_f32;
        let mut sum_sq_l = 0.0_f32;
        let mut sum_sq_r = 0.0_f32;
        let mut peak = 0.0_f32;
        let mut peak_l = 0.0_f32;
        let mut peak_r = 0.0_f32;
        let frames = samples.len() / ch_count;
        if frames == 0 {
            return;
        }

        let bypass_all = bit_perfect
            || (!eq_on && !peq_on && !eight_d_on && !tube_on && !comp_on && !stage_on
                && !norm_gain_active && !cf_on && !lpf_on);
        let inv_32768 = 1.0_f32 / 32768.0;
        let active_bands = self.active_band_count;

        for f in 0..frames {
            // Smooth gain ramp eliminates clicks when normalization changes across tracks
            if !bit_perfect {
                self.current_norm_gain += (self.target_norm_gain - self.current_norm_gain) * 0.004;
            }

            let base = f * ch_count;
            let mut l = samples[base] as f32 * inv_32768;
            let mut r = if ch_count == 2 {
                samples[base + 1] as f32 * inv_32768
            } else {
                l
            };

            if !bypass_all {
                if peq_on {
                    l *= self.peq_preamp_gain;
                    if ch_count == 2 { r *= self.peq_preamp_gain; }
                    for b in 0..self.peq_active_count {
                        let c = &self.peq_coeffs[b];
                        l = self.peq_states[0][b].tick(c, l);
                        if ch_count == 2 {
                            r = self.peq_states[1][b].tick(c, r);
                        }
                    }
                }
                if eq_on {
                    for b in 0..active_bands {
                        let c = &self.eq_coeffs[b];
                        l = self.eq_states[0][b].tick(c, l);
                        if ch_count == 2 {
                            r = self.eq_states[1][b].tick(c, r);
                        }
                    }
                    l = self.bass_states[0].tick(&self.bass_coeffs, l);
                    if ch_count == 2 {
                        r = self.bass_states[1].tick(&self.bass_coeffs, r);
                    }
                }

                // Tube warmth (gentle even/odd harmonic saturation + DC blocker)
                if tube_on {
                    let drv = 1.0 + self.tube_drive * 1.45;
                    let asym = 0.08 * self.tube_drive;
                    let sl = (l * drv + asym * l * l).tanh() / drv.tanh();
                    self.tube_dc_l = self.tube_dc_l * 0.997 + sl * 0.003;
                    l = sl - self.tube_dc_l;
                    if ch_count == 2 {
                        let sr_s = (r * drv + asym * r * r).tanh() / drv.tanh();
                        self.tube_dc_r = self.tube_dc_r * 0.997 + sr_s * 0.003;
                        r = sr_s - self.tube_dc_r;
                    }
                }

                // Gentle RMS Bus Compressor (keeps loudness punchy & balanced)
                if comp_on {
                    let det = l.abs().max(r.abs());
                    let coeff = if det > self.comp_env { comp_atk } else { comp_rel };
                    self.comp_env += coeff * (det - self.comp_env);
                    let thresh = 0.55 - self.comp_amount * 0.25;
                    let gain_c = if self.comp_env > thresh {
                        let over = self.comp_env - thresh;
                        let ratio = 1.0 + self.comp_amount * 2.0; // up to 3:1
                        (thresh + over / ratio) / self.comp_env.max(1e-6)
                    } else {
                        1.0
                    };
                    let makeup = 1.0 + self.comp_amount * 0.18;
                    let g = gain_c * makeup;
                    l *= g;
                    if ch_count == 2 { r *= g; }
                }

                // Mid/Side Stereo Stage Width preserving punchy mono sub-bass below 180 Hz
                if ch_count == 2 && stage_on {
                    let mid = (l + r) * 0.5;
                    let side = (l - r) * 0.5;
                    self.side_lp_state += side_alpha * (side - self.side_lp_state);
                    let side_low = self.side_lp_state;
                    let side_high = side - side_low;
                    let widened = side_low * 0.65_f32.min(self.side_width) + side_high * self.side_width;
                    l = mid + widened;
                    r = mid - widened;
                }

                // Warm zero-allocation stereo Schroeder room reverb
                if eq_on && self.reverb_wet > 0.004 {
                    let wet = self.reverb_wet;
                    let dry = 1.0 - wet * 0.25;
                    let rev_l = self.reverb_l.process(l);
                    let rev_r = if ch_count == 2 { self.reverb_r.process(r) } else { rev_l };
                    l = l * dry + rev_l * wet;
                    if ch_count == 2 {
                        r = r * dry + rev_r * wet;
                    }
                }

                // 8D Orbit Audio (smooth binaural LFO panning)
                if ch_count == 2 && eight_d_on {
                    self.eight_d_phase += eight_d_inc;
                    if self.eight_d_phase > 2.0 * PI {
                        self.eight_d_phase -= 2.0 * PI;
                    }
                    let pan = self.eight_d_phase.sin() * 0.65;
                    let gain_l = (1.0 - pan).clamp(0.32, 1.18);
                    let gain_r = (1.0 + pan).clamp(0.32, 1.18);
                    let depth = 0.88 + 0.12 * self.eight_d_phase.cos();
                    l *= gain_l * depth;
                    r *= gain_r * depth;
                }

                // BS.2B Bauer stereo crossfeed (runs independently when headphones need it)
                if cf_on && ch_count == 2 {
                    let read_pos = (self.cf_pos + MAX_CROSSFEED_DELAY - self.cf_delay_samples) % MAX_CROSSFEED_DELAY;
                    let dl = self.cf_buf_l[read_pos];
                    let dr = self.cf_buf_r[read_pos];
                    self.cf_buf_l[self.cf_pos] = l;
                    self.cf_buf_r[self.cf_pos] = r;
                    self.cf_pos = (self.cf_pos + 1) % MAX_CROSSFEED_DELAY;

                    self.cf_lp_l += self.cf_alpha * (dr - self.cf_lp_l);
                    self.cf_lp_r += self.cf_alpha * (dl - self.cf_lp_r);
                    if self.cf_lp_l.abs() < 1e-24 { self.cf_lp_l = 0.0; }
                    if self.cf_lp_r.abs() < 1e-24 { self.cf_lp_r = 0.0; }

                    l = (l + self.cf_lp_l * self.cf_feed) * self.cf_norm;
                    r = (r + self.cf_lp_r * self.cf_feed) * self.cf_norm;
                }

                // AutoMix soft DJ low-pass filter sweep near track transitions
                if lpf_on {
                    self.automix_lp_l += lpf_alpha * (l - self.automix_lp_l);
                    if self.automix_lp_l.abs() < 1e-24 { self.automix_lp_l = 0.0; }
                    l = self.automix_lp_l;
                    if ch_count == 2 {
                        self.automix_lp_r += lpf_alpha * (r - self.automix_lp_r);
                        if self.automix_lp_r.abs() < 1e-24 { self.automix_lp_r = 0.0; }
                        r = self.automix_lp_r;
                    }
                } else {
                    self.automix_lp_l = l;
                    self.automix_lp_r = r;
                }

                // Loudness normalization + soft-knee tanh ceiling limiter
                let gain = if norm_gain_active { self.current_norm_gain } else { 1.0 };
                l = soft_limit(l * gain);
                if ch_count == 2 {
                    r = soft_limit(r * gain);
                }

                samples[base] = (l * 32767.0).round().clamp(-32768.0, 32767.0) as i16;
                if ch_count == 2 {
                    samples[base + 1] = (r * 32767.0).round().clamp(-32768.0, 32767.0) as i16;
                }
            }

            let mono = if ch_count == 2 { (l + r) * 0.5 } else { l };
            sum_sq += mono * mono;
            sum_sq_l += l * l;
            sum_sq_r += r * r;
            let a = mono.abs();
            let al = l.abs();
            let ar = r.abs();
            if a > peak { peak = a; }
            if al > peak_l { peak_l = al; }
            if ar > peak_r { peak_r = ar; }

            // Subsample every 4th frame into FFT ring (~12 kHz effective analysis rate)
            if (f & 3) == 0 {
                self.fft_ring[self.fft_pos] = mono;
                self.fft_pos = (self.fft_pos + 1) & (FFT_SIZE - 1);
            }
        }

        let inv_frames = 1.0 / frames as f32;
        let rms = (sum_sq * inv_frames).sqrt().clamp(0.0, 1.0);
        let rms_l = (sum_sq_l * inv_frames).sqrt().clamp(0.0, 1.0);
        let rms_r = (sum_sq_r * inv_frames).sqrt().clamp(0.0, 1.0);
        params.rms_bits.store(rms.to_bits() as i32, Ordering::Relaxed);
        params.peak_bits.store(peak.clamp(0.0, 1.0).to_bits() as i32, Ordering::Relaxed);
        params.rms_l_bits.store(rms_l.to_bits() as i32, Ordering::Relaxed);
        params.rms_r_bits.store(rms_r.to_bits() as i32, Ordering::Relaxed);
        params.peak_l_bits.store(peak_l.clamp(0.0, 1.0).to_bits() as i32, Ordering::Relaxed);
        params.peak_r_bits.store(peak_r.clamp(0.0, 1.0).to_bits() as i32, Ordering::Relaxed);
    }

    /// Evaluates the exact cascaded 5-band or 10-band EQ + bass shelf curve in dB (20 Hz..20 kHz).
    pub fn evaluate_response_db(bands_mb: &[i32; NUM_EQ_BANDS], bass_boost: i32, sample_rate: f32, out_db: &mut [f32]) {
        let mut expanded = [0_i32; MAX_EQ_BANDS];
        expanded[..NUM_EQ_BANDS].copy_from_slice(bands_mb);
        Self::evaluate_response_db_ex(NUM_EQ_BANDS, &expanded, bass_boost, sample_rate, out_db);
    }

    pub fn evaluate_response_db_ex(
        band_count: usize,
        bands_mb: &[i32; MAX_EQ_BANDS],
        bass_boost: i32,
        sample_rate: f32,
        out_db: &mut [f32],
    ) {
        let sr = sample_rate.max(8000.0);
        let count = if band_count >= 10 { MAX_EQ_BANDS } else { NUM_EQ_BANDS };
        let mut coeffs = [BiquadCoeffs::identity(); MAX_EQ_BANDS];
        if count == MAX_EQ_BANDS {
            for i in 0..MAX_EQ_BANDS {
                let gain_db = bands_mb[i] as f32 / 100.0;
                coeffs[i] = match i {
                    0 => BiquadCoeffs::low_shelf(sr, BAND10_FREQS_HZ[i], gain_db),
                    9 => BiquadCoeffs::high_shelf(sr, BAND10_FREQS_HZ[i], gain_db),
                    _ => BiquadCoeffs::peaking(sr, BAND10_FREQS_HZ[i], 1.41, gain_db),
                };
            }
        } else {
            for i in 0..NUM_EQ_BANDS {
                let gain_db = bands_mb[i] as f32 / 100.0;
                coeffs[i] = match i {
                    0 => BiquadCoeffs::low_shelf(sr, BAND_FREQS_HZ[i], gain_db),
                    4 => BiquadCoeffs::high_shelf(sr, BAND_FREQS_HZ[i], gain_db),
                    _ => BiquadCoeffs::peaking(sr, BAND_FREQS_HZ[i], 1.15, gain_db),
                };
            }
        }
        let bass_db = (bass_boost as f32 / 1000.0) * 8.5;
        let bass = BiquadCoeffs::low_shelf(sr, 85.0, bass_db);

        let min_log = 20.0_f32.ln();
        let max_log = 20_000.0_f32.ln();
        let denom = (out_db.len().saturating_sub(1)).max(1) as f32;
        for (idx, dst) in out_db.iter_mut().enumerate() {
            let freq = (min_log + (max_log - min_log) * (idx as f32 / denom)).exp();
            let omega = 2.0 * PI * freq / sr;
            let mut mag_sq = bass.magnitude_sq(omega);
            for c in &coeffs[..count] {
                mag_sq *= c.magnitude_sq(omega);
            }
            *dst = 10.0 * mag_sq.log10();
        }
    }

    /// Computes one 1024-pt Hann-windowed radix-2 FFT spectrogram column (0 Hz..Nyquist) in dB (-110..0).
    pub fn compute_spectrogram_column(samples: &[f32], out_db: &mut [f32]) {
        if out_db.is_empty() {
            return;
        }
        let mut re = [0.0_f32; SPEC_FFT_SIZE];
        let mut im = [0.0_f32; SPEC_FFT_SIZE];
        let copy_len = samples.len().min(SPEC_FFT_SIZE);
        for i in 0..copy_len {
            let w = 0.5 * (1.0 - (2.0 * PI * i as f32 / (SPEC_FFT_SIZE - 1) as f32).cos());
            re[i] = samples[i] * w;
        }
        fft_in_place(&mut re, &mut im);

        let half_fft = SPEC_FFT_SIZE / 2;
        let rows = out_db.len().min(half_fft);
        let scale = 1.0 / (SPEC_FFT_SIZE as f32 * 0.25);
        for r in 0..rows {
            let lo = (r * half_fft) / rows;
            let hi = (((r + 1) * half_fft) / rows).max(lo + 1).min(half_fft);
            let mut max_m = 0.0_f32;
            for k in lo..hi {
                let m = (re[k] * re[k] + im[k] * im[k]).sqrt() * scale;
                if m > max_m {
                    max_m = m;
                }
            }
            let db = 20.0 * max_m.max(1e-6).log10();
            out_db[r] = db.clamp(-110.0, 0.0);
        }
    }

    /// Computes 16 smoothed logarithmic spectrum bins using zero-allocation radix-2 FFT.
    pub fn compute_spectrum(&self, out_bins: &mut [f32]) {
        let mut re = [0.0_f32; FFT_SIZE];
        let mut im = [0.0_f32; FFT_SIZE];
        for i in 0..FFT_SIZE {
            let idx = (self.fft_pos + i) & (FFT_SIZE - 1);
            // Hann window
            let w = 0.5 * (1.0 - (2.0 * PI * i as f32 / (FFT_SIZE - 1) as f32).cos());
            re[i] = self.fft_ring[idx] * w;
        }
        fft_in_place(&mut re, &mut im);
        let n_bins = out_bins.len().min(32);
        let half_fft = FFT_SIZE / 2;
        for b in 0..n_bins {
            let lo = ((b as f32 / n_bins as f32).powi(2) * (half_fft - 1) as f32) as usize;
            let hi = (((b + 1) as f32 / n_bins as f32).powi(2) * (half_fft - 1) as f32).ceil() as usize;
            let mut max_m = 0.0_f32;
            for k in lo..=hi.min(half_fft - 1) {
                let m = (re[k] * re[k] + im[k] * im[k]).sqrt() / (FFT_SIZE as f32 * 0.25);
                if m > max_m { max_m = m; }
            }
            out_bins[b] = max_m.clamp(0.0, 1.0);
        }
    }
}

/// Shared iterative in-place radix-2 Cooley-Tukey FFT for any power-of-two slice length.
fn fft_in_place(re: &mut [f32], im: &mut [f32]) {
    let n = re.len();
    let mut j = 0usize;
    for i in 1..n {
        let mut bit = n >> 1;
        while j & bit != 0 {
            j ^= bit;
            bit >>= 1;
        }
        j ^= bit;
        if i < j {
            re.swap(i, j);
            im.swap(i, j);
        }
    }
    let mut len = 2usize;
    while len <= n {
        let half = len >> 1;
        let ang = -2.0 * PI / len as f32;
        let w_len_r = ang.cos();
        let w_len_i = ang.sin();
        for start in (0..n).step_by(len) {
            let mut wr = 1.0_f32;
            let mut wi = 0.0_f32;
            for k in 0..half {
                let u_r = re[start + k];
                let u_i = im[start + k];
                let v_r = re[start + k + half] * wr - im[start + k + half] * wi;
                let v_i = re[start + k + half] * wi + im[start + k + half] * wr;
                re[start + k] = u_r + v_r;
                im[start + k] = u_i + v_i;
                re[start + k + half] = u_r - v_r;
                im[start + k + half] = u_i - v_i;
                let next_wr = wr * w_len_r - wi * w_len_i;
                wi = wr * w_len_i + wi * w_len_r;
                wr = next_wr;
            }
        }
        len <<= 1;
    }
}

#[inline(always)]
fn soft_limit(x: f32) -> f32 {
    if !x.is_finite() {
        return 0.0;
    }
    if x.abs() <= 0.85 {
        x
    } else {
        // Smooth saturation above 0.85 preserving headroom & warmth
        x.signum() * (0.85 + 0.15 * ((x.abs() - 0.85) / 0.15).tanh())
    }
}

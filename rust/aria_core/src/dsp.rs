//! Lock-free, zero-allocation real-time audio DSP engine for Aria.
//! - 5-band RBJ biquad equalizer (Direct Form II Transposed)
//! - Harmonic bass boost shelf (85 Hz)
//! - Mid/Side stereo spatializer with tight mono sub-bass (<180 Hz crossover)
//! - Smooth loudness normalization gain ramping (click-free)
//! - Soft-knee tanh limiter to prevent digital clipping
//! - Exact cascaded biquad frequency response curve evaluation (for UI Canvas)
//! - Zero-allocation radix-2 FFT spectrum estimator & RMS/peak meters

use std::f32::consts::PI;
use std::sync::atomic::{AtomicBool, AtomicI32, Ordering};

pub const NUM_EQ_BANDS: usize = 5;
pub const BAND_FREQS_HZ: [f32; NUM_EQ_BANDS] = [60.0, 230.0, 910.0, 3600.0, 14000.0];
const MAX_CHANNELS: usize = 2;
const FFT_SIZE: usize = 256;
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
    pub bands_mb: [AtomicI32; NUM_EQ_BANDS], // millibels (-1500..+1500)
    pub bass_boost: AtomicI32,               // 0..1000
    pub virtualizer: AtomicI32,              // 0..1000
    pub reverb: AtomicI32,                   // 0..1000 (room warmth wet mix)
    pub norm_gain_mb: AtomicI32,             // -600..+600 millibels
    pub rms_bits: AtomicI32,                 // f32 bits of latest smoothed RMS (0..1)
    pub peak_bits: AtomicI32,                // f32 bits of latest smoothed peak (0..1)
    pub dirty: AtomicBool,
}

impl SharedDspParams {
    pub const fn new() -> Self {
        Self {
            enabled: AtomicBool::new(false),
            bands_mb: [
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
                AtomicI32::new(0),
            ],
            bass_boost: AtomicI32::new(0),
            virtualizer: AtomicI32::new(0),
            reverb: AtomicI32::new(0),
            norm_gain_mb: AtomicI32::new(0),
            rms_bits: AtomicI32::new(0),
            peak_bits: AtomicI32::new(0),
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
    eq_coeffs: [BiquadCoeffs; NUM_EQ_BANDS],
    eq_states: [[BiquadState; NUM_EQ_BANDS]; MAX_CHANNELS],
    bass_coeffs: BiquadCoeffs,
    bass_states: [BiquadState; MAX_CHANNELS],
    reverb_l: ReverbChannel,
    reverb_r: ReverbChannel,
    reverb_wet: f32,
    side_lp_state: f32, // 1st-order LP on side channel to keep sub-bass mono (<180Hz)
    side_width: f32,
    target_norm_gain: f32,
    current_norm_gain: f32,
    fft_ring: [f32; FFT_SIZE],
    fft_pos: usize,
}

impl AudioDspEngine {
    pub const fn new() -> Self {
        Self {
            sample_rate: 48_000.0,
            eq_coeffs: [BiquadCoeffs::identity(); NUM_EQ_BANDS],
            eq_states: [[BiquadState::zero(); NUM_EQ_BANDS]; MAX_CHANNELS],
            bass_coeffs: BiquadCoeffs::identity(),
            bass_states: [BiquadState::zero(); MAX_CHANNELS],
            reverb_l: ReverbChannel::new(),
            reverb_r: ReverbChannel::new(),
            reverb_wet: 0.0,
            side_lp_state: 0.0,
            side_width: 1.0,
            target_norm_gain: 1.0,
            current_norm_gain: 1.0,
            fft_ring: [0.0; FFT_SIZE],
            fft_pos: 0,
        }
    }

    pub fn reset_states(&mut self) {
        self.eq_states = [[BiquadState::zero(); NUM_EQ_BANDS]; MAX_CHANNELS];
        self.bass_states = [BiquadState::zero(); MAX_CHANNELS];
        self.reverb_l.reset();
        self.reverb_r.reset();
        self.side_lp_state = 0.0;
        self.fft_ring = [0.0; FFT_SIZE];
        self.fft_pos = 0;
    }

    fn rebuild_coeffs(&mut self, sample_rate: f32, params: &SharedDspParams) {
        self.sample_rate = sample_rate.max(8000.0);
        for i in 0..NUM_EQ_BANDS {
            let gain_db = params.bands_mb[i].load(Ordering::Relaxed) as f32 / 100.0;
            self.eq_coeffs[i] = match i {
                0 => BiquadCoeffs::low_shelf(self.sample_rate, BAND_FREQS_HZ[i], gain_db),
                4 => BiquadCoeffs::high_shelf(self.sample_rate, BAND_FREQS_HZ[i], gain_db),
                _ => BiquadCoeffs::peaking(self.sample_rate, BAND_FREQS_HZ[i], 1.15, gain_db),
            };
        }
        let bass_db = (params.bass_boost.load(Ordering::Relaxed) as f32 / 1000.0) * 8.5;
        self.bass_coeffs = BiquadCoeffs::low_shelf(self.sample_rate, 85.0, bass_db);
        let virt = (params.virtualizer.load(Ordering::Relaxed) as f32 / 1000.0).clamp(0.0, 1.0);
        self.side_width = 1.0 + virt * 0.65;
        self.reverb_wet = (params.reverb.load(Ordering::Relaxed) as f32 / 1000.0).clamp(0.0, 1.0) * 0.42;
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

        let eq_on = params.enabled.load(Ordering::Relaxed);
        let norm_gain_active = (self.target_norm_gain - 1.0).abs() > 0.01
            || (self.current_norm_gain - 1.0).abs() > 0.01;
        let ch_count = channels.clamp(1, MAX_CHANNELS);

        // One-pole LP coefficient for ~180 Hz mono sub-bass crossover
        let side_alpha = (2.0 * PI * 180.0 / self.sample_rate).clamp(0.001, 0.5);

        let mut sum_sq = 0.0_f32;
        let mut peak = 0.0_f32;
        let frames = samples.len() / ch_count;
        if frames == 0 {
            return;
        }

        let bypass_all = !eq_on && !norm_gain_active;
        let inv_32768 = 1.0_f32 / 32768.0;

        for f in 0..frames {
            // Smooth gain ramp eliminates clicks when normalization changes across tracks
            self.current_norm_gain += (self.target_norm_gain - self.current_norm_gain) * 0.004;

            let base = f * ch_count;
            let mut l = samples[base] as f32 * inv_32768;
            let mut r = if ch_count == 2 {
                samples[base + 1] as f32 * inv_32768
            } else {
                l
            };

            if !bypass_all {
                if eq_on {
                    for b in 0..NUM_EQ_BANDS {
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
                    // Mid/Side spatializer preserving punchy mono sub-bass below 180 Hz
                    if ch_count == 2 && self.side_width > 1.005 {
                        let mid = (l + r) * 0.5;
                        let side = (l - r) * 0.5;
                        self.side_lp_state += side_alpha * (side - self.side_lp_state);
                        let side_low = self.side_lp_state;
                        let side_high = side - side_low;
                        let widened = side_low * 0.65 + side_high * self.side_width;
                        l = mid + widened;
                        r = mid - widened;
                    }
                    // Warm zero-allocation stereo Schroeder room reverb
                    if self.reverb_wet > 0.004 {
                        let wet = self.reverb_wet;
                        let dry = 1.0 - wet * 0.25;
                        let rev_l = self.reverb_l.process(l);
                        let rev_r = if ch_count == 2 { self.reverb_r.process(r) } else { rev_l };
                        l = l * dry + rev_l * wet;
                        if ch_count == 2 {
                            r = r * dry + rev_r * wet;
                        }
                    }
                }

                // Loudness normalization + soft-knee tanh limiter
                l = soft_limit(l * self.current_norm_gain);
                if ch_count == 2 {
                    r = soft_limit(r * self.current_norm_gain);
                }

                samples[base] = (l * 32767.0).round().clamp(-32768.0, 32767.0) as i16;
                if ch_count == 2 {
                    samples[base + 1] = (r * 32767.0).round().clamp(-32768.0, 32767.0) as i16;
                }
            }

            let mono = if ch_count == 2 { (l + r) * 0.5 } else { l };
            sum_sq += mono * mono;
            let a = mono.abs();
            if a > peak { peak = a; }

            // Subsample every 4th frame into FFT ring (~12 kHz effective analysis rate)
            if (f & 3) == 0 {
                self.fft_ring[self.fft_pos] = mono;
                self.fft_pos = (self.fft_pos + 1) & (FFT_SIZE - 1);
            }
        }

        let rms = (sum_sq / frames as f32).sqrt().clamp(0.0, 1.0);
        params.rms_bits.store(rms.to_bits() as i32, Ordering::Relaxed);
        params.peak_bits.store(peak.clamp(0.0, 1.0).to_bits() as i32, Ordering::Relaxed);
    }

    /// Evaluates the exact cascaded EQ + bass shelf curve in dB at `out_db.len()` log-spaced points (20 Hz..20 kHz).
    pub fn evaluate_response_db(bands_mb: &[i32; NUM_EQ_BANDS], bass_boost: i32, sample_rate: f32, out_db: &mut [f32]) {
        let sr = sample_rate.max(8000.0);
        let mut coeffs = [BiquadCoeffs::identity(); NUM_EQ_BANDS];
        for i in 0..NUM_EQ_BANDS {
            let gain_db = bands_mb[i] as f32 / 100.0;
            coeffs[i] = match i {
                0 => BiquadCoeffs::low_shelf(sr, BAND_FREQS_HZ[i], gain_db),
                4 => BiquadCoeffs::high_shelf(sr, BAND_FREQS_HZ[i], gain_db),
                _ => BiquadCoeffs::peaking(sr, BAND_FREQS_HZ[i], 1.15, gain_db),
            };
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
            for c in &coeffs {
                mag_sq *= c.magnitude_sq(omega);
            }
            *dst = 10.0 * mag_sq.log10();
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
        // In-place bit-reversal
        let mut j = 0usize;
        for i in 1..FFT_SIZE {
            let mut bit = FFT_SIZE >> 1;
            while j & bit != 0 {
                j ^= bit;
                bit >>= 1;
            }
            j ^= bit;
            if i < j {
                re.swap(i, j);
            }
        }
        // Butterfly stages
        let mut len = 2usize;
        while len <= FFT_SIZE {
            let half = len >> 1;
            let ang = -2.0 * PI / len as f32;
            let w_len_r = ang.cos();
            let w_len_i = ang.sin();
            for start in (0..FFT_SIZE).step_by(len) {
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

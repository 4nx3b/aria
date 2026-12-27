//! Ultra-fast chroma-aware album artwork palette extractor in Rust.
//! Detects near-grayscale covers so B&W photography stays monochrome instead of
//! picking a random blue tint from a tiny artifact pixel (inspired by Mornye's CoverPalette).

/// Extracts `[primary, secondary, tertiary, deepBg, midBg, isGrayscaleFlag]` ARGB ints
/// from packed ARGB pixel array. Zero JVM heap allocations beyond the 6-int output.
pub fn extract_artwork_palette(pixels: &[i32]) -> [i32; 6] {
    if pixels.is_empty() {
        return [
            0xFFFF5C8A_u32 as i32,
            0xFF9C72FF_u32 as i32,
            0xFF534080_u32 as i32,
            0xFF0E0D14_u32 as i32,
            0xFF211C2E_u32 as i32,
            0,
        ];
    }

    let mut hue_pop = [0_u32; 36]; // 10-degree bins
    let mut hue_sat_sum = [0.0_f32; 36];
    let mut chromatic_count = 0_u32;
    let mut total_count = 0_u32;

    // Subsample if image is larger than ~4096 px so extraction finishes in < 0.2ms
    let stride = (pixels.len() / 4096).max(1);
    for &argb in pixels.iter().step_by(stride) {
        let a = (argb as u32 >> 24) & 0xFF;
        if a < 128 { continue; }
        let r = ((argb as u32 >> 16) & 0xFF) as f32 / 255.0;
        let g = ((argb as u32 >> 8) & 0xFF) as f32 / 255.0;
        let b = (argb as u32 & 0xFF) as f32 / 255.0;
        let (h, s, v) = rgb_to_hsv(r, g, b);
        total_count += 1;
        if s >= 0.14 && v >= 0.12 && v <= 0.96 {
            chromatic_count += 1;
            let bin = ((h / 10.0) as usize).min(35);
            let weight = (1.0 + s * 2.0) as u32;
            hue_pop[bin] += weight;
            hue_sat_sum[bin] += s * weight as f32;
        }
    }

    if total_count == 0 || (chromatic_count as f32 / total_count as f32) < 0.12 {
        return [
            0xFFE6E6EC_u32 as i32,
            0xFFABAAB6_u32 as i32,
            0xFF7B7A88_u32 as i32,
            0xFF0D0D10_u32 as i32,
            0xFF232329_u32 as i32,
            1,
        ];
    }

    // Score dominant chromatic bin with gentle neighborhood smoothing
    let mut best_bin = 0usize;
    let mut best_score = 0.0_f32;
    for i in 0..36 {
        let prev = hue_pop[(i + 35) % 36] as f32;
        let curr = hue_pop[i] as f32;
        let next = hue_pop[(i + 1) % 36] as f32;
        let smoothed = prev * 0.35 + curr + next * 0.35;
        if smoothed > best_score {
            best_score = smoothed;
            best_bin = i;
        }
    }

    // Pick a contrasting secondary hue at least 30 degrees away
    let mut sec_bin = (best_bin + 12) % 36;
    let mut sec_score = 0.0_f32;
    for i in 0..36 {
        let dist = ((i as i32 - best_bin as i32).abs()).min(36 - (i as i32 - best_bin as i32).abs());
        if dist < 4 { continue; }
        let s = hue_pop[i] as f32;
        if s > sec_score {
            sec_score = s;
            sec_bin = i;
        }
    }

    let p_hue = best_bin as f32 * 10.0 + 5.0;
    let p_sat = if hue_pop[best_bin] > 0 {
        (hue_sat_sum[best_bin] / hue_pop[best_bin] as f32).clamp(0.42, 0.85)
    } else { 0.65 };

    let s_hue = if sec_score > 0.0 { sec_bin as f32 * 10.0 + 5.0 } else { (p_hue + 38.0) % 360.0 };
    let s_sat = if hue_pop[sec_bin] > 0 {
        (hue_sat_sum[sec_bin] / hue_pop[sec_bin] as f32).clamp(0.32, 0.72)
    } else { (p_sat * 0.8).clamp(0.30, 0.65) };

    let primary = hsv_to_argb(p_hue, p_sat, 0.88);
    let secondary = hsv_to_argb(s_hue, s_sat, 0.68);
    let tertiary = hsv_to_argb((p_hue + 18.0) % 360.0, (p_sat * 0.75).min(0.62), 0.46);
    let mid_bg = hsv_to_argb(p_hue, (p_sat * 0.85).min(0.70), 0.28);
    let deep_bg = hsv_to_argb(s_hue, (s_sat * 0.85).min(0.65), 0.11);

    [primary, secondary, tertiary, deep_bg, mid_bg, 0]
}

fn rgb_to_hsv(r: f32, g: f32, b: f32) -> (f32, f32, f32) {
    let max = r.max(g).max(b);
    let min = r.min(g).min(b);
    let d = max - min;
    let h = if d < 1e-6 {
        0.0
    } else if (max - r).abs() < 1e-6 {
        60.0 * (((g - b) / d).rem_euclid(6.0))
    } else if (max - g).abs() < 1e-6 {
        60.0 * (((b - r) / d) + 2.0)
    } else {
        60.0 * (((r - g) / d) + 4.0)
    };
    let s = if max < 1e-6 { 0.0 } else { d / max };
    (h, s, max)
}

fn hsv_to_argb(h: f32, s: f32, v: f32) -> i32 {
    let c = v * s;
    let hh = (h / 60.0).rem_euclid(6.0);
    let x = c * (1.0 - (hh % 2.0 - 1.0).abs());
    let (r1, g1, b1) = match hh as i32 {
        0 => (c, x, 0.0),
        1 => (x, c, 0.0),
        2 => (0.0, c, x),
        3 => (0.0, x, c),
        4 => (x, 0.0, c),
        _ => (c, 0.0, x),
    };
    let m = v - c;
    let r = ((r1 + m) * 255.0).round().clamp(0.0, 255.0) as u32;
    let g = ((g1 + m) * 255.0).round().clamp(0.0, 255.0) as u32;
    let b = ((b1 + m) * 255.0).round().clamp(0.0, 255.0) as u32;
    (0xFF00_0000_u32 | (r << 16) | (g << 8) | b) as i32
}

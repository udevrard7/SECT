// SECT worker Rust — cadence adaptative (port de internal/worker/cadence.go,
// ADR-0013 §11.4 mesure M1) : le poll de la file respecte les mêmes fenêtres
// et planchers que les workers Go — le compute Neon peut suspendre la nuit,
// les ticks sont alignés sur la grille horaire de leur intervalle.
use chrono::{DateTime, Timelike, Utc};
use std::time::Duration;

use crate::config::Config;

/// Faut-il appliquer le plancher nocturne ? (fenêtre pouvant franchir minuit,
/// évaluée dans l'heure LOCALE de la TZ configurée).
fn in_night_window(local_hour: u32, start: u32, end: u32) -> bool {
    if start == end {
        false
    } else if start < end {
        local_hour >= start && local_hour < end
    } else {
        // fenêtre franchissant minuit (ex. 22h→6h)
        local_hour >= start || local_hour < end
    }
}

/// Intervalle effectif au moment t : max(plancher fenêtre courante, base).
pub fn effective_interval(cfg: &Config, now: DateTime<Utc>) -> Duration {
    let local = now + chrono::Duration::seconds(cfg.tz_offset_secs);
    let floor = if cfg.night_enabled
        && in_night_window(local.hour(), cfg.night_start_hour, cfg.night_end_hour)
    {
        cfg.night_min_interval
    } else {
        cfg.day_min_interval
    };
    let mut interval = cfg.base_poll;
    if floor > interval {
        interval = floor;
    }
    interval
}

/// Prochaine échéance alignée sur la GRILLE de l'intervalle (frontières
/// horaires :00/:15/:30 pour 15 min — les 4 workers Go nocturnes et le poll
/// Rust partagent alors UNE fenêtre d'éveil, cf. ADR-0013 « alignement
/// grille horaire »).
pub fn next_tick(cfg: &Config, now: DateTime<Utc>) -> DateTime<Utc> {
    let interval = effective_interval(cfg, now);
    let secs = interval.as_secs().max(1);
    // Alignement sur la grille minute-depuis-minuit LOCAL (la TZ de déploiement
    // est UTC+0 — grille = frontières horaires).
    let local = now + chrono::Duration::seconds(cfg.tz_offset_secs);
    let secs_into_day: u64 =
        local.hour() as u64 * 3600 + local.minute() as u64 * 60 + local.second() as u64;
    let mut wait = secs - (secs_into_day % secs);
    if wait == 0 {
        wait = secs;
    }
    now + chrono::Duration::seconds(wait as i64)
}


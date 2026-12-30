use serde::{Deserialize, Serialize};

use crate::app::AppInfo;
use crate::utils::{char_range_to_utf16, normalize_text};

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct SearchResult {
    pub package_name: String,
    pub activity_name: String,
    pub label: String,
    pub category: String,
    pub score: i32,
    /// UTF-16 code-unit ranges `[start, end)` in `label` for direct Android Spannable highlight.
    pub match_ranges: Vec<[usize; 2]>,
}

/// Fuzzy + prefix/substring score for a single label against a normalized query.
fn score_match(label: &str, pkg: &str, query_norm: &str) -> Option<(i32, Vec<[usize; 2]>)> {
    if query_norm.is_empty() {
        return Some((0, Vec::new()));
    }

    let label_chars: Vec<char> = label.chars().collect();
    let label_lower: Vec<char> = label_chars
        .iter()
        .map(|c| c.to_lowercase().next().unwrap_or(*c))
        .collect();
    let query_chars: Vec<char> = query_norm.chars().collect();

    // 1. Exact prefix match (highest priority)
    if label_lower.len() >= query_chars.len()
        && label_lower[..query_chars.len()] == query_chars[..]
    {
        let range = char_range_to_utf16(label, 0, query_chars.len());
        return Some((1000 - (label_lower.len() as i32 - query_chars.len() as i32), vec![range]));
    }

    // 2. Contiguous substring match
    if query_chars.len() <= label_lower.len() {
        for start in 0..=(label_lower.len() - query_chars.len()) {
            if label_lower[start..start + query_chars.len()] == query_chars[..] {
                let word_boundary_bonus = if start == 0
                    || matches!(label_chars[start - 1], ' ' | '-' | '_' | '.')
                {
                    120
                } else {
                    0
                };
                let range = char_range_to_utf16(label, start, start + query_chars.len());
                return Some((750 + word_boundary_bonus - start as i32 * 4, vec![range]));
            }
        }
    }

    // 3. Ordered subsequence fuzzy match (e.g. "wa" -> "WhatsApp")
    let mut qi = 0usize;
    let mut score = 0i32;
    let mut prev_match: Option<usize> = None;
    let mut raw_ranges: Vec<(usize, usize)> = Vec::new();

    for (li, ch) in label_lower.iter().enumerate() {
        if qi < query_chars.len() && *ch == query_chars[qi] {
            let is_boundary = li == 0 || matches!(label_chars[li - 1], ' ' | '-' | '_' | '.');
            let is_consecutive = prev_match.map(|p| p + 1 == li).unwrap_or(false);

            score += 20;
            if is_boundary {
                score += 35;
            }
            if is_consecutive {
                score += 25;
                if let Some(last) = raw_ranges.last_mut() {
                    last.1 = li + 1;
                }
            } else {
                raw_ranges.push((li, li + 1));
            }
            prev_match = Some(li);
            qi += 1;
        }
    }

    if qi == query_chars.len() {
        let ranges = raw_ranges
            .into_iter()
            .map(|(s, e)| char_range_to_utf16(label, s, e))
            .collect();
        return Some((400 + score - label_lower.len() as i32, ranges));
    }

    // 4. Fallback: match inside package name (no label highlight)
    if pkg.to_lowercase().contains(query_norm) {
        return Some((200, Vec::new()));
    }

    None
}

pub fn search_apps(
    apps: &[AppInfo],
    query: &str,
    category_filter: &str,
    include_hidden: bool,
) -> Vec<SearchResult> {
    let q_norm = normalize_text(query);
    let cat_norm = category_filter.trim();
    let filter_all = cat_norm.is_empty() || cat_norm.eq_ignore_ascii_case("all");
    let filter_fav = cat_norm.eq_ignore_ascii_case("favorites");

    let mut results: Vec<SearchResult> = apps
        .iter()
        .filter(|app| include_hidden || !app.is_hidden)
        .filter(|app| {
            if filter_all {
                true
            } else if filter_fav {
                app.is_favorite
            } else {
                app.category.eq_ignore_ascii_case(cat_norm)
            }
        })
        .filter_map(|app| {
            let (score, match_ranges) = score_match(&app.label, &app.package_name, &q_norm)?;
            Some(SearchResult {
                package_name: app.package_name.clone(),
                activity_name: app.activity_name.clone(),
                label: app.label.clone(),
                category: app.category.clone(),
                score,
                match_ranges,
            })
        })
        .collect();

    if q_norm.is_empty() {
        results.sort_by(|a, b| {
            normalize_text(&a.label)
                .cmp(&normalize_text(&b.label))
                .then_with(|| a.package_name.cmp(&b.package_name))
        });
    } else {
        results.sort_by(|a, b| {
            b.score
                .cmp(&a.score)
                .then_with(|| normalize_text(&a.label).cmp(&normalize_text(&b.label)))
        });
    }

    results
}

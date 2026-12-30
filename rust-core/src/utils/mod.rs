use thiserror::Error;

#[derive(Debug, Error)]
pub enum SoraError {
    #[error("JSON parse error: {0}")]
    Json(#[from] serde_json::Error),
    #[error("Invalid input: {0}")]
    InvalidInput(String),
}

/// Normalize text for case-insensitive matching while collapsing whitespace.
pub fn normalize_text(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    let mut prev_space = false;
    for ch in input.trim().chars() {
        if ch.is_whitespace() {
            if !prev_space {
                out.push(' ');
                prev_space = true;
            }
        } else {
            for lower in ch.to_lowercase() {
                out.push(lower);
            }
            prev_space = false;
        }
    }
    out
}

/// Convert a byte-based range in a lowercase string to UTF-16 code-unit range
/// matching the original string's char positions (safe for Android Spannable).
pub fn char_range_to_utf16(original: &str, char_start: usize, char_end: usize) -> [usize; 2] {
    let mut utf16_idx = 0usize;
    let mut start_u16 = 0usize;
    let mut end_u16 = 0usize;
    for (ci, ch) in original.chars().enumerate() {
        if ci == char_start {
            start_u16 = utf16_idx;
        }
        utf16_idx += ch.len_utf16();
        if ci + 1 == char_end {
            end_u16 = utf16_idx;
            break;
        }
    }
    if end_u16 < start_u16 {
        end_u16 = utf16_idx;
    }
    [start_u16, end_u16]
}

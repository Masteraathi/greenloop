"""Basic word filter for community handles and posts."""

from __future__ import annotations

import re

BLOCKED_TERMS = {
    "spammer",
    "scam",
    "phishing",
    "fakeproof",
    "cheat",
    "slur",
    "abuse",
}


def check_content_filter(text: str) -> list[str]:
    """Return any matched blocked terms. Matches are routed to moderation instead of auto-published."""
    lowered = text.lower()
    tokens = set(re.findall(r"[a-z0-9_]+", lowered))
    return sorted(term for term in BLOCKED_TERMS if term in tokens or term in lowered)

"""Lightweight in-memory rate limiter for anti-spam endpoints (e.g. follows)."""

from __future__ import annotations

import time
from collections import defaultdict, deque


class SlidingWindowRateLimiter:
    def __init__(self, max_requests: int, window_seconds: int) -> None:
        self.max_requests = max_requests
        self.window_seconds = window_seconds
        self._hits: dict[str, deque[float]] = defaultdict(deque)

    def allow(self, key: str) -> bool:
        now = time.time()
        cutoff = now - self.window_seconds
        q = self._hits[key]
        while q and q[0] < cutoff:
            q.popleft()
        if len(q) >= self.max_requests:
            return False
        q.append(now)
        return True

    def reset(self) -> None:
        self._hits.clear()


follow_rate_limiter = SlidingWindowRateLimiter(max_requests=500, window_seconds=86400)
auth_rate_limiter = SlidingWindowRateLimiter(max_requests=60, window_seconds=60)

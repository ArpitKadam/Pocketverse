# SPDX-License-Identifier: GPL-3.0-only
"""Finds the bursts of motion in a screen recording and times them (used for docs/design/ANIMATIONS_MEASURED.md).

Usage: python -I tools/capture/motion.py <video.mp4> [threshold]
Prints one line per burst: start, end, duration in milliseconds and the frame count. A burst is a run of frames whose
mean absolute difference from the previous frame is above the threshold (default 0.6 on a 0..255 scale), with gaps of up
to 3 still frames bridged. Frame times come from the video's own timestamps, so a recording with a variable frame
rate (Android's screenrecord is one) is timed correctly; the timing is as good as the recorder's frame spacing.
"""
import sys

import cv2
import numpy as np


def main() -> int:
    path = sys.argv[1]
    threshold = float(sys.argv[2]) if len(sys.argv) > 2 else 0.6
    cap = cv2.VideoCapture(path)
    prev = None
    diffs = []
    times = []
    while True:
        ok, frame = cap.read()
        if not ok:
            break
        small = cv2.cvtColor(cv2.resize(frame, (180, 320)), cv2.COLOR_BGR2GRAY).astype(np.float32)
        t = cap.get(cv2.CAP_PROP_POS_MSEC)
        if prev is not None:
            diffs.append(float(np.mean(np.abs(small - prev))))
            times.append(t)
        prev = small
    cap.release()
    if not diffs:
        print("no frames")
        return 1
    moving = [d > threshold for d in diffs]
    bursts = []
    start = None
    still = 0
    for i, m in enumerate(moving):
        if m:
            if start is None:
                start = i
            still = 0
        elif start is not None:
            still += 1
            if still > 3:
                bursts.append((start, i - still))
                start = None
    if start is not None:
        bursts.append((start, len(moving) - 1))
    print("frames=%d duration=%.0fms" % (len(diffs) + 1, times[-1]))
    for a, b in bursts:
        print("burst %6.0f ms -> %6.0f ms  = %5.0f ms  (%d frames, peak diff %.1f)" % (times[a], times[b], times[b] - times[a], b - a + 1, max(diffs[a:b + 1])))
    return 0


if __name__ == "__main__":
    sys.exit(main())

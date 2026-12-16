"""Small offline checks. The timing values here test boundaries only."""
from pathlib import Path
import unittest

import timings


def repeat(script, prefix, frame, server):
    text = Path(__file__).with_name(script+'.txt').read_text(encoding='ascii')
    commands = [s.split() for s in text.splitlines() if s and not s.startswith('#')]
    runs = []
    for i in range(3):
        meta = dict(run=prefix+str(i), sha256=prefix, java='17', forge='40', seeds='42',
                    width='1600', height='900', **{'Dcheck.reload': 'false'})
        rows = [dict(run=meta['run'], pixels='1600x900', five_min=True, frame_p95_us=frame,
                     server_p95_us=server) for _ in commands]
        runs.append(timings.Tour(None, meta, commands, rows, []))
    return runs


class TimingChecks(unittest.TestCase):
    def test_upper_quantiles(self):
        self.assertEqual(timings.statistics(range(100)),
                         dict(n=100, p50_us=50, p95_us=95, p99_us=99, max_us=99))

    def test_warnings(self):
        old = repeat('perf_old', 'old', 20_000, 44_000)
        new = repeat('perf_city', 'new', 26_000, 50_000)
        pairs = timings.compare(old, new)
        self.assertEqual(len(pairs), 4*(3+1))
        self.assertTrue(all(row['frame_alert'] and not row['server_alert'] for row in pairs))
        for row in new[0].rows:
            row.update(frame_p95_us=25_999, server_p95_us=50_001)
        pairs = timings.compare(old, new)
        self.assertTrue(pairs[0]['server_alert'] and not pairs[0]['frame_alert'])
        self.assertEqual(pairs[3]['change_pct'], 30)
        self.assertFalse(pairs[3]['server_alert'])

    def test_reject_unmatched_conditions(self):
        old = repeat('perf_terrain', 'old', 20_000, 44_000)
        new = repeat('perf_terrain', 'new', 20_000, 44_000)
        self.assertEqual(len(timings.compare(old, new)), 3*(3+1))
        self.assertRaises(ValueError, timings.compare, old[:2], new[:2])
        new[0].meta['seeds'] = '0'
        self.assertRaises(ValueError, timings.compare, old, new)
        new[0].meta['seeds'] = '42'
        new[0].rows[2]['five_min'] = False
        self.assertRaises(ValueError, timings.compare, old, new)
        new[0].rows[2]['five_min'] = True
        new[0].commands[0][4] = '999'
        self.assertRaises(ValueError, timings.compare, old, new)


if __name__ == '__main__':
    unittest.main()

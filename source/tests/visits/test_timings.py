"""Small offline checks. The timing values here test boundaries only."""
from pathlib import Path
from tempfile import TemporaryDirectory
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

    def test_gate_and_customer_clocks(self):
        commands = [s.split() for s in (
            'walk gate2 2 0 morning 4200', 'trade loaf2 2 0 market buy_bread 1',
            'serve r1h5 5 0 market buy_bread 1')]
        rows = [{}, dict(verified=True, use_attempts=1), dict(verified=True, use_attempts=2)]
        with TemporaryDirectory() as d:
            run = timings.Tour(Path(d), dict(run='check'), commands, rows, [])
            self.assertEqual(timings.access_rows(run), [])  # Older observer.
            lines = []
            for cmd, actions in zip(commands, (
                    'start clear steady outside gate inside counter',
                    'start use open quote confirm receipt verified',
                    'start counter steady use retry use open quote confirm receipt verified')):
                for label in actions.split():
                    lines.append(f'{cmd[1]}\t{label}\t{1000*len(lines)}\n')
            path = run.folder/'access.tsv'
            path.write_text(''.join(lines), encoding='ascii')
            walk, serve = timings.access_rows(run)
            self.assertEqual((walk['gate_ms'], walk['inside_ms'], walk['counter_ms']), (4, 5, 6))
            self.assertEqual((walk['counter_to_open_ms'], walk['confirm_to_receipt_ms']), (3, 1))
            self.assertEqual((serve['first_use_to_open_ms'], serve['last_use_to_open_ms']), (3, 1))
            self.assertNotIn('gate_ms', serve)
            self.assertEqual(serve['retries'], 1)
            rows[2]['use_attempts'] = 1
            self.assertRaises(ValueError, timings.access_rows, run)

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

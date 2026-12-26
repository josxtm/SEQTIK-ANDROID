"""Neutral numeric fixtures only. No driver, engine or synthesized sound."""
import struct
import unittest
from review_trace import analyze


def row(**overrides):
    record = dict(generation=1, frame=0, valid=1, start_ns=0, end_ns=5000,
                  underruns=0, discontinuities=0)
    return {**record, **overrides}


class TraceTest(unittest.TestCase):
    def test_partial(self):
        for size in (128, 256, 512, 1024):
            result = analyze([row()], 44100, size, struct.pack('<ff', 1, -1))
            self.assertEqual(result['missing'], size - 1)
            self.assertEqual((result['full_scale'], result['rms']), (2, 1))
            self.assertIsNone(result['effective_hz'])

    def test_time(self):
        data = [row(valid=128), row(frame=128, valid=128, start_ns=4_000_000,
                                   end_ns=8_000_001, underruns=2)]
        result = analyze(data, 32000, 128)
        self.assertEqual(result['dispatch_deviation_ns']['p99'], 0)
        self.assertEqual(result['over_budget'], 1)
        self.assertEqual(result['underruns'], 2)

    def test_reject(self):
        for rows in ([], [row(valid=129)], [row(underruns=-1)], [row(generation=0)],
                     [row(), row()], [row(), row(frame=128, generation=2, start_ns=5000)],
                     [row(), row(frame=128, start_ns=4999)], [row(valid=True)]):
            with self.assertRaises(ValueError):
                analyze(rows, 44100, 128)

    def test_invalid_pcm(self):
        for raw in (b'', struct.pack('<ff', float('nan'), 0), bytes(16)):
            with self.assertRaises(ValueError):
                analyze([row()], 44100, 128, raw)


if __name__ == '__main__':
    unittest.main()

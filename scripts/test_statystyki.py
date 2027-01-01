"""Verify the offline dashboard accepts only the private CLI's suppressed histogram format."""
import subprocess
import unittest
from pathlib import Path


class DashboardTest(unittest.TestCase):
    def test_grouped_reports(self):
        page = Path(__file__).with_name('statystyki.html').read_text(encoding='utf-8')
        self.assertIn("default-src 'none'", page)
        for token in ('innerHTML', 'eval(', 'fetch(', 'XMLHttpRequest', 'localStorage', 'https://'):
            self.assertNotIn(token, page)
        script = page.split('<script>', 1)[1].split('</script>', 1)[0]
        self.assertIn('function parseReport(', script)
        tests = r"""
const assert = require("node:assert/strict");
const header = "month_utc,release,limited,group,tier,metric,range,samples\n";
const one = "202701,1.0.5,0,threads,1,fps,90..120,20";
const two = "202612,1.0.4-classic,1,water,0,p99,50+,32";
const valid = parseReport(header + one + "\r\n" + two + "\r\n");
assert.equal(valid.values.size,2);
assert.deepEqual(valid.periods,["202701","202612"]);
assert.deepEqual(valid.versions,["1.0.5","1.0.4-classic"]);
assert.equal(parseReport(header).values.size,0);
for (const sample of [one + "\n" + one, one + ",unexpected", one.replace("threads","__proto__"),
    one.replace("1.0.5","<text>"),one.replace("202701","202713"),one.replace("fps","unknown"),
    one.replace("90..120","90"),one.slice(0,-2)+"19",one.slice(0,-2)+"NaN",
    two.replace("water,0","water,2"),two.replace("1,water","2,water"),"{}"]) {
    assert.throws(()=>parseReport(header+sample));
}
"""
        subprocess.run(['node', '-'], input=script.split('const el =', 1)[0] + tests, text=True,
                       encoding='utf-8', check=True, timeout=10)

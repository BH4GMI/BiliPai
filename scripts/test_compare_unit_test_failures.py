import contextlib
import io
import tempfile
import unittest
from pathlib import Path

import compare_unit_test_failures as gate


class CompareUnitTestFailuresTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        self.directories = {module: self.root / module for module in gate.MODULES}
        for path in self.directories.values():
            path.mkdir()
        self.write_xml("design-system", '<testcase classname="Example" name="run()"/>')

    def write_xml(self, module, cases, total=1, filename="TEST-Example.xml"):
        (self.directories[module] / filename).write_text(
            f'<testsuite tests="{total}">{cases}</testsuite>', encoding="utf-8"
        )

    def test_module_identity_error_and_parameterized_method(self):
        self.write_xml("app", '<testcase classname="Example" name="run()"><error/></testcase>'
                       '<testcase classname="Example" name="run(String)[1]"/>', total=2)
        snapshot = self.root / "snapshot.tsv"
        with contextlib.redirect_stdout(io.StringIO()):
            gate.write_snapshot(self.directories, snapshot)
        self.assertEqual(gate.read_snapshot(snapshot), {
            ("app", "Example", "run"): gate.FAILED,
            ("app", "Example", "run(String)[1]"): gate.PASSED,
            ("design-system", "Example", "run"): gate.PASSED,
        })

    def test_duplicate_in_module_fails_even_if_last_case_passes(self):
        self.write_xml("app", '<testcase classname="Example" name="run"><failure/></testcase>')
        self.write_xml("app", '<testcase classname="Example" name="run()"/>', filename="TEST-Other.xml")
        with self.assertRaisesRegex(ValueError, "failed.*TEST-Example.xml.*TEST-Other.xml"):
            gate.read_results(self.directories)

    def test_missing_empty_corrupt_and_inconsistent_reports_are_rejected(self):
        with self.assertRaisesRegex(ValueError, "app"):
            gate.read_results(self.directories)
        cases = (
            '<testsuite tests="0"/>',
            '<testsuite',
            '<testsuite tests="2"><testcase classname="C" name="m"/></testsuite>',
            '<testsuite tests="1"><testcase name="m"/></testsuite>',
            '<testsuite tests="1"><testcase classname="C"/></testsuite>',
        )
        for xml in cases:
            with self.subTest(xml=xml), self.assertRaises(ValueError):
                (self.directories["app"] / "TEST-Example.xml").write_text(xml, encoding="utf-8")
                gate.read_results(self.directories)

    def test_skips_and_missing_cases_block_while_existing_failure_can_remain(self):
        before = self.root / "before.tsv"
        after = self.root / "after.tsv"
        app = "app\tExample\trun\t"
        design = "design-system\tExample\trun\tpassed\n"
        for old, new, expected in (
            ("failed", app + "failed\n", 0),
            ("failed", app + "passed\n", 0),
            ("failed", app + "skipped\n", 1),
            ("passed", app + "skipped\n", 1),
            ("passed", app + "failed\n", 1),
            ("passed", app + "passed\napp\tExample\tnew\tskipped\n", 1),
            ("passed", "app\tExample\treplacement\tpassed\n", 1),
            ("skipped", app + "skipped\n", 0),
        ):
            with self.subTest(old=old, new=new), contextlib.redirect_stdout(io.StringIO()):
                before.write_text(app + old + "\n" + design, encoding="utf-8")
                after.write_text(new + design, encoding="utf-8")
                self.assertEqual(gate.compare(before, after), expected)

    def test_legacy_and_unknown_snapshot_states_fail(self):
        snapshot = self.root / "bad.tsv"
        for row in ("Example#run\tpassed", "app\tExample\trun\tunknown"):
            with self.subTest(row=row), self.assertRaises(ValueError):
                snapshot.write_text(row, encoding="utf-8")
                gate.read_snapshot(snapshot)

    def test_minimum_is_checked_per_module(self):
        snapshot = self.root / "snapshot.tsv"
        floor = self.root / "floor.txt"
        snapshot.write_text("app\tC\tm\tpassed\ndesign-system\tC\tm\tpassed\n", encoding="utf-8")
        floor.write_text("app=1\ndesign-system=2\n", encoding="utf-8")
        with contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(gate.compare(snapshot, snapshot, floor), 1)


if __name__ == "__main__":
    unittest.main()

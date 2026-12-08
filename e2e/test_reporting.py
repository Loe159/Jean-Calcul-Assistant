import hashlib
import json
from pathlib import Path
import tempfile
import unittest
from subprocess import CompletedProcess
from report import visual_result, render
from run import (SCENARIOS, check_instrumentation_results, complete_png, gradle_build_tasks,
                 parse_args, redact, require_gradle_tasks)


class EvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.directory = Path(self.temp.name)
        self.image = self.directory / 'empty.png'
        self.image.write_bytes(b'synthetic-image')
        digest = hashlib.sha256(self.image.read_bytes()).hexdigest()
        self.capture = {'status': 'PASS', 'path': 'empty.png', 'sha256': digest}
        self.review = {'status': 'FAIL', 'sha256': digest, 'opened_with': 'native image viewer',
                       'observation': 'Composer hidden by red overlay'}

    def test_png_alone_does_not_pass_visual_review(self):
        self.assertEqual(visual_result(self.directory, self.capture, {})[0], 'NOT_RUN')

    def test_observation_and_native_opening_are_required(self):
        self.review['opened_with'] = ''
        self.assertEqual(visual_result(self.directory, self.capture, self.review)[0], 'NOT_RUN')

    def test_changed_image_invalidates_review(self):
        self.image.write_bytes(b'different-image')
        self.assertEqual(visual_result(self.directory, self.capture, self.review)[0], 'NOT_RUN')

    def test_motivated_review_retains_failure(self):
        self.assertEqual(visual_result(self.directory, self.capture, self.review)[0], 'FAIL')

    def test_deliberate_defect_must_fail_to_prove_detection(self):
        report = {'attempt': 1, 'commit': 'synthetic', 'working_tree_dirty': False,
                  'api': 35, 'serial': 'emulator-5580', 'technical': {'status': 'PASS'},
                  'captures': {name: self.capture for name in SCENARIOS}}
        (self.directory / 'report.json').write_text(json.dumps(report))
        reviews = {name: {**self.review, 'status': 'PASS'} for name in SCENARIOS}
        (self.directory / 'visual-review.json').write_text(json.dumps(reviews))
        self.assertEqual(render(self.directory), ('PASS', 'FAIL'))
        reviews['regression_fixture']['status'] = 'FAIL'
        (self.directory / 'visual-review.json').write_text(json.dumps(reviews))
        self.assertEqual(render(self.directory), ('PASS', 'PASS'))
        text = (self.directory / 'report.md').read_text()
        self.assertIn('| Tests JVM | NOT_RUN |', text)
        self.assertIn('| Lint | NOT_RUN |', text)

    def test_gradle_success_cannot_mask_xml_failure(self):
        (self.directory / 'TEST-device.xml').write_text(
            '<testsuite><properties><property name="device" value="emulator-5580"/>'
            '</properties><testcase name="example"><failure>broken</failure></testcase></testsuite>')
        with self.assertRaises(RuntimeError):
            check_instrumentation_results(self.directory, 'emulator-5580')

    def test_missing_device_results_cannot_pass(self):
        with self.assertRaises(RuntimeError):
            check_instrumentation_results(self.directory, 'emulator-5580')

    def test_empty_or_truncated_screenshot_is_not_a_png(self):
        import base64
        png = base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aF9sAAAAASUVORK5CYII=')
        self.assertTrue(complete_png(png))
        for incomplete in (b'', png[:8], png[:-1]):
            with self.subTest(size=len(incomplete)):
                self.assertFalse(complete_png(incomplete))

    def test_started_task_in_failed_build_cannot_validate_apk(self):
        result = CompletedProcess([], 1, '> Task :app:assembleDebug\n')
        with self.assertRaises(RuntimeError):
            require_gradle_tasks(result, ('assembleDebug',))

    def test_build_task_selection(self):
        apk_tasks = ('assembleDebug', 'assembleDebugAndroidTest')
        self.assertEqual(gradle_build_tasks(parse_args([]).with_gates), apk_tasks)
        self.assertEqual(gradle_build_tasks(parse_args(['--with-gates']).with_gates),
                         apk_tasks + ('testDebugUnitTest', 'lintDebug'))

    def test_success_without_expected_task_cannot_use_old_apk(self):
        result = CompletedProcess([], 0, 'BUILD SUCCESSFUL\n')
        with self.assertRaises(RuntimeError):
            require_gradle_tasks(result, ('assembleDebug',))

    def test_completed_cached_build_tasks_are_valid_evidence(self):
        result = CompletedProcess([], 0, '> Task :app:assembleDebug UP-TO-DATE\n'
                                  '> Task :app:testDebugUnitTest FROM-CACHE\n')
        require_gradle_tasks(result, ('assembleDebug', 'testDebugUnitTest'))

    def test_secret_redaction(self):
        value = redact('Bearer abc123 token=private user@example.org')
        self.assertNotIn('abc123', value)
        self.assertNotIn('private', value)
        self.assertNotIn('user@example.org', value)


if __name__ == '__main__':
    unittest.main()

import unittest
from apk_policy import ALLOWED, verify

BASE = """package: name='dev.gaurav.tasks'
minSdkVersion:'26'
targetSdkVersion:'37'
launchable-activity: name='dev.gaurav.tasks.MainActivity'
""" + "".join(f"uses-permission: name='{p}'\n" for p in ALLOWED)


class ReleasePolicy(unittest.TestCase):
    def test_normal(self):
        verify(BASE)

    def test_rejects_unexpected_builds(self):
        for changed in [BASE.replace("37", "36"), BASE + "application-debuggable",
                        BASE.replace("dev.gaurav.tasks", "wrong"),
                        BASE + "uses-permission: name='android.permission.READ_CALENDAR'",
                        BASE.replace("POST_NOTIFICATIONS", "CAMERA")]:
            with self.subTest(changed=changed), self.assertRaises(ValueError):
                verify(changed)

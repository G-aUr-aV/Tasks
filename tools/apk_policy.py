"""Check the release artifact independently of its Gradle configuration."""
import re
import sys

ALLOWED = {"android.permission." + name for name in (
    "INTERNET", "ACCESS_NETWORK_STATE", "RECEIVE_BOOT_COMPLETED", "POST_NOTIFICATIONS"
)} | {"dev.gaurav.tasks.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"}


def verify(report):
    for item in ("package: name='dev.gaurav.tasks'", "minSdkVersion:'26'",
                 "targetSdkVersion:'37'", "launchable-activity: name='dev.gaurav.tasks.MainActivity'"):
        if item not in report:
            raise ValueError("Missing " + item)
    if "application-debuggable" in report or "application-testOnly" in report:
        raise ValueError("Test-only release")
    permissions = set(re.findall(r"^uses-permission[^:]*: name='([^']+)'", report, re.M))
    if permissions != ALLOWED:
        raise ValueError(f"Unexpected permission change: {permissions ^ ALLOWED}")


if __name__ == "__main__":
    verify(sys.stdin.read())

import pathlib,unittest
from foreground import foreground_status,PACKAGE,launch_report_valid,displayed_component
A=(pathlib.Path(__file__).parent/"build112-focus-fixture.txt").read_text()
class ForegroundTest(unittest.TestCase):
    def test_build112(self):self.assertTrue(foreground_status(A,"","3748")["ok"])
    def test_full_window(self):self.assertTrue(foreground_status(A,"mCurrentFocus=Window{123 u0 "+PACKAGE+"/.MainActivity}","3748")["ok"])
    def test_other_window(self):self.assertFalse(foreground_status(A,"mCurrentFocus=Window{123 u0 com.android.launcher3/.Launcher}","3748")["ok"])
    def test_locked(self):self.assertFalse(foreground_status(A,"mKeyguardShowing=true","3748")["ok"])
    def test_dead(self):self.assertFalse(foreground_status(A,"","")["ok"])
    def test_not_resumed(self):self.assertFalse(foreground_status("","mCurrentFocus=Window{123 u0 "+PACKAGE+"/.MainActivity}","3748")["ok"])
    def test_focused_app_only(self):
        a="\n".join(l for l in A.splitlines() if not ("mCurrentFocus" in l or "mFocusedWindow" in l))
        self.assertFalse(foreground_status(a,"","3748")["ok"])
        self.assertTrue(foreground_status(a,"","3748",ui_package=PACKAGE)["ok"])
    def test_build113_wait_timeout_then_displayed(self):
        c=PACKAGE+"/com.wriggleblast.game.MainActivity"
        self.assertTrue(launch_report_valid("Status: timeout\nActivity: "+c+"\nWaitTime: 10193",c))
        self.assertFalse(displayed_component("",c))
        self.assertTrue(displayed_component("I ActivityTaskManager: Displayed "+c+": +16s350ms",c))
        self.assertFalse(displayed_component("I ActivityTaskManager: Displayed com.android.launcher3/.Launcher: +2s",c))
    def test_android_35_displayed_includes_user(self):
        c=PACKAGE+"/com.wriggleblast.game.MainActivity"
        self.assertTrue(displayed_component("I ActivityTaskManager: Displayed "+c+" for user 0: +7s984ms",c))
        self.assertFalse(displayed_component("I ActivityTaskManager: Displayed "+c+"Alias for user 0: +7s984ms",c))
    def test_invalid_start_is_not_deferred(self):
        c=PACKAGE+"/com.wriggleblast.game.MainActivity"
        self.assertFalse(launch_report_valid("Error: Activity class does not exist",c))
        self.assertFalse(launch_report_valid("Status: ok\nActivity: com.android.launcher3/.Launcher",c))
if __name__=="__main__":unittest.main()

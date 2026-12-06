import pathlib,unittest
from foreground import foreground_status,PACKAGE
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
if __name__=="__main__":unittest.main()

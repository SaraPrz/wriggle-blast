"""Foreground checks for Android 30+; do not infer foreground from a screenshot or PID alone."""
import re
PACKAGE="com.wriggleblast.game.v2preview"

def component_packages(dump, labels):
    result=[]
    for line in dump.splitlines():
        if not any(re.match(r"\s*"+re.escape(label)+r"(?:\s*[:=]|\s+)",line) for label in labels):
            continue
        result.extend(re.findall(r"(?<![\w.])([a-zA-Z][\w]*(?:\.[\w]+)+)/[.\w$]+",line))
    return result

def foreground_status(activity,window,pid,top="",ui_package="",package=PACKAGE):
    resumed=component_packages(activity,("mResumedActivity","topResumedActivity","ResumedActivity","Resumed"))
    focused=component_packages(window,("mCurrentFocus","mFocusedWindow"))
    if not focused:
        focused=component_packages(activity,("mCurrentFocus","mFocusedWindow"))
    focused_app=component_packages(window+"\n"+activity,("mFocusedApp",))
    top_pkgs=component_packages(top,("ACTIVITY",))
    locked=bool(re.search(r"\b(?:mKeyguardShowing|isKeyguardShowing)=true\b",activity+"\n"+window))
    alive=bool(re.fullmatch(r"\s*\d+(?:\s+\d+)*\s*",pid))
    # A resumed secondary-display activity or stale focused-app value cannot override another foreground window.
    front=(focused[-1]==package) if focused else (package in focused_app and (package in top_pkgs or ui_package==package))
    return dict(ok=alive and not locked and package in resumed and front,
                alive=alive,locked=locked,resumed=resumed,focused=focused,focused_app=focused_app,top=top_pkgs,ui_package=ui_package)

# Android am start -W can report its internal wait timeout before ActivityTaskManager
# reports Displayed. Require actual first-frame event for the resolved component on
# cold launch; timeout itself is neither success nor failure evidence.
def launch_report_valid(report, component):
    return bool(re.search(r"(?m)^Status: (?:ok|timeout)\s*$", report)) and ("Activity: "+component) in report and not re.search(r"(?m)^(?:Error|Exception):", report)

def displayed_component(log, component):
    return any(re.search(r"\bDisplayed\s+"+re.escape(component)+r"(?: for user \d+)?:\s+\+", line) for line in log.splitlines())

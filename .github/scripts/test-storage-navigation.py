#!/usr/bin/env python3
import re
import subprocess
import time
from xml.etree import ElementTree


def adb(*args):
    result = subprocess.run(["adb", *args], text=True, capture_output=True, check=True)
    return result.stdout


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/termux-ui.xml")
    xml = adb("shell", "cat", "/sdcard/termux-ui.xml")
    return tuple(ElementTree.fromstring(xml).iter("node"))


def bounds(node):
    return tuple(map(int, re.findall(r"\d+", node.get("bounds"))))


def position(node):
    left, top, right, bottom = bounds(node)
    return (left + right) // 2, (top + bottom) // 2


def find(node_list, label, below=0):
    matches = [
        position(node)
        for node in node_list
        if label in (node.get("text"), node.get("content-desc")) and position(node)[1] > below
    ]
    return max(matches, key=lambda point: point[1], default=None)


def wait_for(search, description):
    deadline = time.monotonic() + 25
    while time.monotonic() < deadline:
        try:
            result = search(nodes())
            if result:
                return result
        except (ElementTree.ParseError, subprocess.CalledProcessError):
            pass
        time.sleep(0.5)
    raise AssertionError(f"UI did not show {description}")


def tap(label):
    x, y = map(str, wait_for(lambda node_list: find(node_list, label), label))
    adb("shell", "input", "tap", x, y)


def select_file(label):
    def locate_or_scroll(node_list):
        match = find(node_list, label)
        if match:
            return match
        scrollable = [bounds(node) for node in node_list if node.get("scrollable") == "true"]
        if scrollable:
            left, top, right, bottom = max(scrollable, key=lambda item: item[3] - item[1])
            x = str((left + right) // 2)
            height = bottom - top
            adb("shell", "input", "swipe", x, str(top + height * 3 // 4),
                x, str(top + height // 4), "400")
        return None

    x, y = map(str, wait_for(locate_or_scroll, label))
    adb("shell", "input", "swipe", x, y, x, y, "650")


def check_picker(source, labels):
    select_file(source)
    tap("复制")

    def ordered(node_list):
        title = find(node_list, "复制 1 项")
        if not title:
            return False
        rows = [find(node_list, label, below=title[1]) for label in labels]
        return all(rows) and rows[0][1] < rows[1][1] < rows[2][1]

    wait_for(ordered, " → ".join(labels))


def wait_for_file(*command):
    for _ in range(10):
        try:
            adb("shell", *command)
            return
        except subprocess.CalledProcessError:
            time.sleep(0.5)
    raise AssertionError("Copied file was not found")



def main():
    for permission in ("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE"):
        adb("shell", "pm", "grant", "com.termux", f"android.permission.{permission}")
    adb("shell", "run-as", "com.termux", "mkdir", "-p",
        "files/home/VerifyAppDir", "files/home/project-storage/VerifyProjectDir")
    adb("shell", "run-as", "com.termux", "touch",
        "files/home/check-home-copy.txt", "files/home/project-storage/check-project.txt")
    adb("shell", "mkdir", "-p", "/sdcard/VerifySystemDir")
    adb("shell", "touch", "/sdcard/check-system-copy.txt")
    adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "0")
    adb("shell", "am", "force-stop", "com.termux")
    adb("shell", "am", "start", "-W", "-n", "com.termux/com.termux.app.TermuxActivity")
    tap("工具")

    check_picker("check-home-copy.txt", ("系统存储", "项目存储", "VerifyAppDir"))
    tap("系统存储")
    tap("确认粘贴")
    wait_for_file("test", "-f", "/sdcard/check-home-copy.txt")

    tap("应用存储")
    check_picker("check-system-copy.txt", ("应用存储", "项目存储", "VerifySystemDir"))
    tap("应用存储")
    tap("确认粘贴")
    wait_for_file("run-as", "com.termux", "test", "-f", "files/home/check-system-copy.txt")

    tap("项目")
    check_picker("check-project.txt", ("系统存储", "应用存储", "VerifyProjectDir"))
    tap("取消")
    print("Verified all storage picker orders and bidirectional HOME/shared-storage copying.")


if __name__ == "__main__":
    main()

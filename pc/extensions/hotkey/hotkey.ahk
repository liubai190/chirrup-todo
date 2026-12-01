; 极雀待办 · 全局热键扩展（自建，替代上游 hotkey-ext.exe）
; 为什么要自己写：上游那份是 AutoHotkey 编译脚本，默认会往系统托盘塞一个图标，
; 被 taskkill /F 强杀时来不及注销，托盘里就留下删不掉的幽灵图标。
; 这里 #NoTrayIcon 从源头不注册托盘图标，功能只有一条：Alt+C 把窗口叫到前面。

#NoTrayIcon
#NoEnv
; Off 而不是 Force：带 --show 参数的那种临时实例不能把常驻的那个顶掉
#SingleInstance, Off
SetBatchLines, -1
SetTitleMatchMode, 2
; 必须 On：ESC 会把窗口 hide 掉，隐藏窗口默认查不到，Alt+C 就会误判成"没在跑"再拉起一个
DetectHiddenWindows, On

WinTitle := "极雀待办 ahk_class Neutralinojs_webview"

; 本脚本在 <应用根>\extensions\hotkey\ 下，往上两级就是应用根
SplitPath, A_ScriptDir, , ExtParent
AppDir := ExtParent . "\..\"
AppExe := AppDir . "ChirrupTodo-win_x64.exe"

; --show：被主程序叫来当"唤回器"，亮出已有窗口就退，不常驻、不抢热键
; 注意这里不能用 WinExist/WinShow 一把梭：新实例自己也有个同名窗口（而且它是可见的），
; WinExist 抓到的往往是那个新的，真正的老窗口还藏在后台。所以枚举全部同名窗口，
; 只把隐藏的那几个亮出来。
if (A_Args.Length() > 0 && A_Args[1] = "--show")
{
    WinGet, idList, List, %WinTitle%
    Loop, %idList%
    {
        thisId := idList%A_Index%
        if (thisId = "")
            continue
        if !DllCall("IsWindowVisible", "Ptr", thisId)
        {
            WinShow, ahk_id %thisId%
            WinRestore, ahk_id %thisId%
            WinActivate, ahk_id %thisId%
        }
    }
    ExitApp
}

; 应用已经不在了就自己退，别留一个看不见的进程
lastSeen := A_TickCount
SetTimer, WatchApp, 2000
return

; Alt+C 是开关：
;   - 窗口不在前台（藏在后台或被别的窗口盖着）→ 亮出来并切到前面
;   - 窗口本来就在前台 → 再按一下是"收起来"，不是退出：进程留着、托盘留着，随时能再叫回来
!c::
    thisHwnd := WinExist(WinTitle)
    if (thisHwnd)
    {
        ; 必须同时看可见性：WinHide 之后前台句柄还赖在这个窗口上（焦点没转走），
        ; 只判 WinActive 会让第二下 Alt+C 又走 WinHide，窗口永远回不来
        isVisible := DllCall("IsWindowVisible", "Ptr", thisHwnd, "Int")
        if (isVisible && WinActive("ahk_id " thisHwnd))
        {
            ; 跟 ESC 收进后台是同一个结果，只是不经过应用，所以应用那边靠 500ms 的
            ; 可见性轮询收尾（停语音、回来时刷新列表）
            WinHide, ahk_id %thisHwnd%
            return
        }
        ; 被 ESC 或 Alt+C 收起来的窗口要先 WinShow，不然 WinActivate 对隐藏窗口没反应
        WinShow, ahk_id %thisHwnd%
        WinRestore, ahk_id %thisHwnd%
        WinActivate, ahk_id %thisHwnd%
    }
    else
    {
        Run, "%AppExe%", %AppDir%
    }
return

WatchApp:
    Process, Exist, ChirrupTodo-win_x64.exe
    if (ErrorLevel)
        lastSeen := A_TickCount
    else if (A_TickCount - lastSeen > 4000)
        ExitApp
return

// neu build 之后的收尾补丁
// 1) 把 neutralino.config.json 放到 exe 同目录
//    —— Neutralino 运行时读的是 exe 旁边的磁盘配置，resources.neu 里那份只有 CLI 自己用。
//    少了它，程序会退回默认配置：800×600、标题 Neutralinojs、加载默认欢迎页。
// 2) 给 exe 清单加 dpiAware，否则 125% 缩放下托盘只分到 16px 槽位（别的应用是 20px），
//    图标看起来就小了一圈。
import fs from 'node:fs';
import path from 'node:path';
import * as ResEdit from 'resedit';

const root = path.resolve(import.meta.dirname ?? '.');
const outDir = path.join(root, 'dist', 'ChirrupTodo');

// --- 1) 配置跟着 exe 走 ---
const cfgSrc = path.join(root, 'neutralino.config.json');
const cfgDst = path.join(outDir, 'neutralino.config.json');
fs.copyFileSync(cfgSrc, cfgDst);
console.log('[post_build] 配置已放到', path.relative(root, cfgDst));

// --- 2) 清单加 DPI 感知 ---
const exePath = path.join(outDir, 'ChirrupTodo-win_x64.exe');
const manifest = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<assembly xmlns="urn:schemas-microsoft-com:asm.v1" manifestVersion="1.0">
  <trustInfo xmlns="urn:schemas-microsoft-com:asm.v3">
    <security>
      <requestedPrivileges>
        <requestedExecutionLevel level="asInvoker" uiAccess="false" />
      </requestedPrivileges>
    </security>
  </trustInfo>
  <application xmlns="urn:schemas-microsoft-com:asm.v3">
    <windowsSettings>
      <dpiAware xmlns="http://schemas.microsoft.com/SMI/2005/WindowsSettings">true/pm</dpiAware>
      <dpiAwareness xmlns="http://schemas.microsoft.com/SMI/2016/WindowsSettings">PerMonitorV2</dpiAwareness>
    </windowsSettings>
  </application>
</assembly>`;

const exe = ResEdit.NtExecutable.from(fs.readFileSync(exePath), { ignoreCert: true });
const res = ResEdit.NtExecutableResource.from(exe);
res.replaceResourceEntryFromString(24, 1, 1033, manifest);
res.outputResource(exe);
fs.writeFileSync(exePath, Buffer.from(exe.generate()));
console.log('[post_build] exe 清单已写入 PerMonitorV2 感知');

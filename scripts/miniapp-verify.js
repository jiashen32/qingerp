/**
 * 小程序静态校验脚本（由 scripts/miniapp-verify.sh 调用）：
 * 1. JSON.parse 所有 *.json
 * 2. app.json pages / tabBar 对应的页面文件存在（.js/.json/.wxml）
 * 3. 所有 *.js 用 node --check 校验语法（CommonJS）
 * 4. 页面/组件 usingComponents 引用路径存在
 * 5. WXML 标签简单配对检查（忽略自闭合标签与注释）
 * 6. 路由目标页面检查：wx.navigateTo/switchTab/reLaunch 的 url 必须对应 app.json pages 中存在的页面
 * 7. WXML 表达式兼容性检查：禁止「括号/字符串字面量后直接取下标」（如 (a || b)[0]），微信 wcc 编译报 unexpected token `[`
 * 8. WXML 事件处理器检查：bindtap/catchtap 等绑定的方法必须在对应页面/组件的 JS 中定义
 */
const fs = require('fs')
const path = require('path')
const { execFileSync } = require('child_process')

const root = path.resolve(process.argv[2] || path.join(__dirname, '..', 'miniapp'))
const errors = []
const stats = { json: 0, js: 0, wxml: 0, pages: 0, components: 0 }

/**
 * 递归收集目录下所有文件。
 * @param {string} dir 目录
 * @param {string[]} out 输出数组
 * @returns {string[]} 文件列表
 */
function walk(dir, out) {
  for (const name of fs.readdirSync(dir)) {
    const full = path.join(dir, name)
    const st = fs.statSync(full)
    if (st.isDirectory()) walk(full, out)
    else out.push(full)
  }
  return out
}

const files = walk(root, [])

// 1. JSON 合法性
for (const f of files.filter((f) => f.endsWith('.json'))) {
  try {
    JSON.parse(fs.readFileSync(f, 'utf8'))
    stats.json++
  } catch (e) {
    errors.push(`JSON 解析失败: ${path.relative(root, f)} -> ${e.message}`)
  }
}

// 2. app.json 页面与 tabBar
let appJson = null
try {
  appJson = JSON.parse(fs.readFileSync(path.join(root, 'app.json'), 'utf8'))
} catch (e) {
  errors.push(`app.json 无法解析: ${e.message}`)
}
const pageSet = new Set()
if (appJson) {
  for (const key of ['window', 'style', 'sitemapLocation']) {
    if (!appJson[key]) errors.push(`app.json 缺少字段 ${key}`)
  }
  if (appJson.window && appJson.window.navigationBarTitleText !== '轻舟进销存') {
    errors.push('app.json window.navigationBarTitleText 应为「轻舟进销存」')
  }
  if (!Array.isArray(appJson.pages) || appJson.pages.length === 0) {
    errors.push('app.json pages 为空')
  }
  for (const p of appJson.pages || []) {
    stats.pages++
    pageSet.add('/' + p)
    for (const ext of ['.js', '.json', '.wxml']) {
      if (!fs.existsSync(path.join(root, p + ext))) errors.push(`页面文件缺失: ${p}${ext}`)
    }
  }
  const tabs = (appJson.tabBar && appJson.tabBar.list) || []
  if (tabs.length !== 4) errors.push(`tabBar 应有 4 项，实际 ${tabs.length}`)
  for (const t of tabs) {
    if (!(appJson.pages || []).includes(t.pagePath)) errors.push(`tabBar 页面不在 pages 中: ${t.pagePath}`)
  }
}

// 3. JS 语法检查
for (const f of files.filter((f) => f.endsWith('.js'))) {
  try {
    execFileSync(process.execPath, ['--check', f], { stdio: 'pipe' })
    stats.js++
  } catch (e) {
    errors.push(`JS 语法错误: ${path.relative(root, f)} -> ${String(e.stderr || e.message).split('\n')[0]}`)
  }
}

// 4. usingComponents 引用检查
for (const f of files.filter((f) => f.endsWith('.json'))) {
  let json
  try {
    json = JSON.parse(fs.readFileSync(f, 'utf8'))
  } catch (e) {
    continue
  }
  const using = json.usingComponents
  if (!using || typeof using !== 'object') continue
  for (const [name, ref] of Object.entries(using)) {
    const base = ref.startsWith('/') ? path.join(root, ref.slice(1)) : path.resolve(path.dirname(f), ref)
    if (!fs.existsSync(base + '.js')) errors.push(`组件缺失: ${path.relative(root, f)} -> ${name}=${ref}`)
  }
  if (json.component === true) stats.components++
}

// 5. WXML 简单标签配对检查
const VOID_TAGS = new Set(['input', 'image', 'icon', 'progress', 'checkbox', 'radio', 'switch', 'slider', 'textarea', 'canvas', 'import', 'include'])
for (const f of files.filter((f) => f.endsWith('.wxml'))) {
  stats.wxml++
  let src = fs.readFileSync(f, 'utf8').replace(/<!--[\s\S]*?-->/g, '')
  const stack = []
  const re = /<\/?([a-zA-Z][\w-]*)((?:"[^"]*"|'[^']*'|[^>"'])*)>/g
  let m
  while ((m = re.exec(src)) !== null) {
    const tag = m[1]
    const attrs = m[2] || ''
    if (m[0].startsWith('</')) {
      if (stack.length === 0) {
        errors.push(`WXML 标签多余闭合: ${path.relative(root, f)} </${tag}>`)
      } else {
        const open = stack.pop()
        if (open !== tag) errors.push(`WXML 标签不匹配: ${path.relative(root, f)} <${open}> vs </${tag}>`)
      }
    } else if (!/\/\s*$/.test(attrs) && !VOID_TAGS.has(tag)) {
      stack.push(tag)
    }
  }
  if (stack.length > 0) errors.push(`WXML 标签未闭合: ${path.relative(root, f)} -> ${stack.join(', ')}`)
}

// 7. WXML 表达式兼容性：`(expr)[i]` / `'str'[i]` 在微信 wcc 中编译失败
// 8. 事件处理器存在性：bind*/catch* 绑定的方法需在对应 JS 中定义
for (const f of files.filter((f) => f.endsWith('.wxml'))) {
  const src = fs.readFileSync(f, 'utf8').replace(/<!--[\s\S]*?-->/g, '')
  const rel = path.relative(root, f)
  // 7. 表达式检查
  const expRe = /\{\{([\s\S]*?)\}\}/g
  let em
  while ((em = expRe.exec(src)) !== null) {
    const expr = em[1]
    if (/\)\s*\[|['"]\s*\[/.test(expr)) {
      errors.push(`WXML 表达式不兼容（下标前需先用 wxs 或 JS 计算）: ${rel} -> {{${expr.trim()}}}`)
    }
  }
  // 8. 事件处理器检查
  let jsSrc = ''
  const jsFile = f.replace(/\.wxml$/, '.js')
  if (fs.existsSync(jsFile)) jsSrc = fs.readFileSync(jsFile, 'utf8')
  const handlerRe = /\b(?:bind|catch|capture-bind|capture-catch)(?::)?[a-z]+="([A-Za-z_$][\w$]*)"/g
  let hm
  while ((hm = handlerRe.exec(src)) !== null) {
    const handler = hm[1]
    if (!jsSrc) continue
    const defRe = new RegExp('(^|[^\\w$.])' + handler + '\\s*\\(')
    if (!defRe.test(jsSrc)) {
      errors.push(`WXML 事件处理器未定义: ${rel} -> ${handler}（${path.relative(root, jsFile)}）`)
    }
  }
}

// 6. 路由目标检查：wx.navigateTo/switchTab/reLaunch 的 url 必须为已注册页面
if (pageSet.size > 0) {
  for (const f of files.filter((f) => f.endsWith('.js'))) {
    const src = fs.readFileSync(f, 'utf8')
    const re = /wx\.(navigateTo|switchTab|reLaunch|redirectTo)\(\s*\{\s*url:\s*['"`]([^'"`?]+)/g
    let m
    while ((m = re.exec(src)) !== null) {
      const target = m[2]
      if (!pageSet.has(target)) errors.push(`路由目标未注册: ${path.relative(root, f)} -> ${target}`)
    }
  }
}

console.log(`miniapp-verify: json=${stats.json} js=${stats.js} wxml=${stats.wxml} pages=${stats.pages} components=${stats.components}`)
if (errors.length > 0) {
  console.error(`FAIL (${errors.length})`)
  for (const e of errors) console.error('  - ' + e)
  process.exit(1)
}
console.log('PASS')

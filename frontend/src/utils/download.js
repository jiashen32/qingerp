/**
 * 文件下载工具：把 axios 的 Blob 响应保存为本地文件。
 */

/**
 * 从响应头 Content-Disposition 中解析文件名（支持 filename*=UTF-8''xxx 与 filename="xxx"）。
 * @param {Object} headers axios 响应头
 * @returns {string} 解析出的文件名，未找到返回空字符串
 */
export function filenameFromHeaders(headers) {
  const cd = headers && (headers['content-disposition'] || headers['Content-Disposition'])
  if (!cd) return ''
  const mUtf8 = /filename\*=\s*UTF-8''([^;]+)/i.exec(cd)
  if (mUtf8 && mUtf8[1]) {
    try {
      return decodeURIComponent(mUtf8[1].trim().replace(/^"|"$/g, ''))
    } catch (e) {
      return mUtf8[1].trim()
    }
  }
  const mPlain = /filename\s*=\s*"?([^";]+)"?/i.exec(cd)
  return mPlain && mPlain[1] ? mPlain[1].trim() : ''
}

/**
 * 将 axios Blob 响应保存为文件并触发浏览器下载。
 * @param {Object} res axios 原始响应（responseType: 'blob'）
 * @param {string} [fallbackName='下载.xlsx'] 响应头无文件名时的兜底文件名
 * @returns {string} 实际使用的文件名
 */
export function downloadBlob(res, fallbackName = '下载.xlsx') {
  const blob = res && res.data instanceof Blob ? res.data : res
  const name = filenameFromHeaders(res && res.headers) || fallbackName
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = name
  a.style.display = 'none'
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  // 延迟释放，避免部分浏览器下载尚未开始即失效
  setTimeout(() => URL.revokeObjectURL(url), 1000)
  return name
}

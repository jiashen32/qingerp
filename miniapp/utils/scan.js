/**
 * 扫码工具：wx.scanCode 的 Promise 封装 + 扫码结果解析（复用 logic.parseScan）。
 */
var logic = require('./logic')

/**
 * 调起微信扫码。
 * @param {{onlyFromCamera?: boolean}} [options] 扫码选项
 * @returns {Promise<{type: string, productId: number|null, barcode: string, raw: string}>}
 *   扫码结果解析；用户取消时 reject
 */
function scanCode(options) {
  var opts = options || {}
  return new Promise(function (resolve, reject) {
    wx.scanCode({
      onlyFromCamera: !!opts.onlyFromCamera,
      scanType: ['barCode', 'qrCode'],
      success: function (res) {
        var raw = (res && (res.result || res.path)) || ''
        var parsed = logic.parseScan(raw)
        resolve({
          type: parsed.type,
          productId: parsed.productId,
          barcode: parsed.barcode,
          raw: raw
        })
      },
      fail: function (err) {
        reject(err)
      }
    })
  })
}

module.exports = {
  scanCode: scanCode,
  parseScan: logic.parseScan
}

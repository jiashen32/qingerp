/**
 * 表单校验工具（与后端 DTO 校验规则对齐）。
 */

/**
 * 必填校验规则。
 * @param {string} [message='此项为必填项'] 错误提示
 * @param {string} [trigger='blur'] 触发方式
 * @returns {Object} Element Plus 校验规则
 */
export function required(message = '此项为必填项', trigger = 'blur') {
  return { required: true, message, trigger }
}

/**
 * 字符串长度范围规则。
 * @param {number} min 最小长度
 * @param {number} max 最大长度
 * @param {string} [trigger='blur'] 触发方式
 * @returns {Object} 校验规则
 */
export function lengthRange(min, max, trigger = 'blur') {
  return {
    min,
    max,
    message: `长度须为 ${min}-${max} 位`,
    trigger
  }
}

/**
 * 手机号格式校验规则（中国 11 位手机号，非必填时允许空）。
 * @param {boolean} [requiredFlag=false] 是否必填
 * @returns {Object} 校验规则
 */
export function phone(requiredFlag = false) {
  return {
    validator: (rule, value, callback) => {
      if (value === undefined || value === null || value === '') {
        if (requiredFlag) callback(new Error('请输入手机号'))
        else callback()
        return
      }
      if (!/^1[3-9]\d{9}$/.test(String(value))) {
        callback(new Error('手机号格式不正确'))
      } else {
        callback()
      }
    },
    trigger: 'blur'
  }
}

/**
 * 邮箱格式校验规则（非必填时允许空）。
 * @returns {Object} 校验规则
 */
export function email() {
  return {
    validator: (rule, value, callback) => {
      if (value === undefined || value === null || value === '') {
        callback()
        return
      }
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(String(value))) {
        callback(new Error('邮箱格式不正确'))
      } else {
        callback()
      }
    },
    trigger: 'blur'
  }
}

/**
 * 数值范围校验规则（非必填时允许空）。
 * @param {number} min 最小值
 * @param {number} max 最大值
 * @param {string} [message] 错误提示
 * @returns {Object} 校验规则
 */
export function numberRange(min, max, message) {
  return {
    validator: (rule, value, callback) => {
      if (value === undefined || value === null || value === '') {
        callback()
        return
      }
      const n = Number(value)
      if (!Number.isFinite(n)) {
        callback(new Error('请输入数字'))
        return
      }
      if ((min !== undefined && n < min) || (max !== undefined && n > max)) {
        callback(new Error(message || `数值须在 ${min} ~ ${max} 之间`))
      } else {
        callback()
      }
    },
    trigger: 'blur'
  }
}

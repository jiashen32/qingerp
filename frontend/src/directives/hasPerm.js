import { useUserStore } from '@/stores/user'

/**
 * 判断当前元素对应绑定值是否满足权限。
 * 绑定值可为权限码字符串或权限码数组（任一命中）；ADMIN 角色通配。
 * @param {string|string[]} value 权限码
 * @returns {boolean} 是否有权限
 */
function checkPerm(value) {
  const store = useUserStore()
  return store.hasPerm(value)
}

/**
 * 按钮级权限指令 `v-hasPerm="'purchase:order:audit'"`。
 * 无权限时将元素从 DOM 中移除。
 */
export const hasPerm = {
  mounted(el, binding) {
    if (!checkPerm(binding.value)) {
      el.parentNode && el.parentNode.removeChild(el)
    }
  },
  updated(el, binding) {
    if (binding.value === binding.oldValue) return
    // 权限由登录态决定，运行期一般不变；仅作兜底移除
    if (!checkPerm(binding.value)) {
      el.parentNode && el.parentNode.removeChild(el)
    }
  }
}

export default hasPerm

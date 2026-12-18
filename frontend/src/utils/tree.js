/**
 * 通用树工具：平铺数组 ↔ 嵌套树。
 * 约定：每个节点输出 `children: []`，原对象字段保持不变（浅拷贝）。
 */

/**
 * 将平铺列表构建成树。
 * - 无父节点、父节点为 0、父节点不存在（孤儿）或构成环的节点都作为根节点保留，不丢数据。
 * - 同一层按 `sort` 升序，其次按原数组顺序。
 * @param {Array<Object>} list 平铺数据
 * @param {string} [idKey='id'] 主键字段
 * @param {string} [parentKey='parentId'] 父键字段
 * @param {string} [sortKey='sort'] 排序字段
 * @returns {Array<Object>} 树形数组
 */
export function buildTree(list, idKey = 'id', parentKey = 'parentId', sortKey = 'sort') {
  if (!Array.isArray(list) || list.length === 0) return []

  const nodes = new Map()
  const pidOf = new Map()
  const order = new Map()
  for (let i = 0; i < list.length; i++) {
    const raw = list[i]
    if (!raw || raw[idKey] === undefined || raw[idKey] === null) continue
    const id = raw[idKey]
    if (nodes.has(id)) continue
    nodes.set(id, { ...raw, children: [] })
    pidOf.set(id, raw[parentKey])
    order.set(id, i)
  }

  // 沿 parent 链向上走，判断是否会回到 startId（成环）
  const reaches = (startId, targetId) => {
    let curId = startId
    let steps = 0
    const guard = nodes.size + 1
    while (curId !== undefined && curId !== null && steps++ < guard) {
      if (curId === targetId) return true
      curId = pidOf.get(curId)
    }
    return false
  }

  const roots = []
  for (const id of nodes.keys()) {
    const pid = pidOf.get(id)
    const parent = pid !== undefined && pid !== null && pid !== 0 && pid !== '0' ? nodes.get(pid) : null
    if (parent && parent !== nodes.get(id) && !reaches(pid, id)) {
      parent.children.push(nodes.get(id))
    } else {
      roots.push(nodes.get(id))
    }
  }

  sortNodes(roots, sortKey, order, idKey)
  return roots
}

/**
 * 递归排序树节点（同层按 sort 升序，其次按原始顺序）。
 * @param {Array<Object>} arr 节点数组
 * @param {string} sortKey 排序字段
 * @param {Map} order 原始顺序表
 * @param {string} idKey 主键字段
 */
function sortNodes(arr, sortKey, order, idKey) {
  arr.sort((a, b) => {
    const sa = a[sortKey] === null || a[sortKey] === undefined || a[sortKey] === '' ? Number.MAX_SAFE_INTEGER : Number(a[sortKey])
    const sb = b[sortKey] === null || b[sortKey] === undefined || b[sortKey] === '' ? Number.MAX_SAFE_INTEGER : Number(b[sortKey])
    if (Number.isFinite(sa) && Number.isFinite(sb) && sa !== sb) return sa - sb
    return (order.get(a[idKey]) ?? 0) - (order.get(b[idKey]) ?? 0)
  })
  for (const n of arr) {
    if (n.children && n.children.length) sortNodes(n.children, sortKey, order, idKey)
  }
}

/**
 * 将树展开为前序平铺列表（不修改原树）。
 * @param {Array<Object>} tree 树形数组
 * @returns {Array<Object>} 平铺列表
 */
export function flattenTree(tree) {
  const out = []
  const walk = (nodes) => {
    if (!Array.isArray(nodes)) return
    for (const n of nodes) {
      out.push(n)
      if (n.children && n.children.length) walk(n.children)
    }
  }
  walk(tree)
  return out
}

/**
 * 收集树中所有叶子节点 id。
 * @param {Array<Object>} tree 树形数组
 * @param {string} [idKey='id'] 主键字段
 * @returns {Array<*>} 叶子 id 列表
 */
export function collectLeafIds(tree, idKey = 'id') {
  const out = []
  const walk = (nodes) => {
    if (!Array.isArray(nodes)) return
    for (const n of nodes) {
      if (n.children && n.children.length) walk(n.children)
      else out.push(n[idKey])
    }
  }
  walk(tree)
  return out
}

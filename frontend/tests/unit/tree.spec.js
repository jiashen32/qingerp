import { describe, it, expect } from 'vitest'
import { buildTree, flattenTree, collectLeafIds } from '@/utils/tree'

describe('utils/tree', () => {
  const flat = [
    { id: 1, parentId: 0, name: '根A' },
    { id: 2, parentId: 1, name: '子A1' },
    { id: 3, parentId: 0, name: '根B' },
    { id: 4, parentId: 2, name: '孙A1a' }
  ]

  it('buildTree 正确嵌套并按 sort 排序', () => {
    const tree = buildTree(flat, 'id', 'parentId')
    expect(tree).toHaveLength(2)
    expect(tree[0].name).toBe('根A')
    expect(tree[0].children).toHaveLength(1)
    expect(tree[0].children[0].name).toBe('子A1')
    expect(tree[0].children[0].children[0].name).toBe('孙A1a')
    expect(tree[1].children).toEqual([])
  })

  it('buildTree 空数组返回空数组', () => {
    expect(buildTree([], 'id', 'parentId')).toEqual([])
    expect(buildTree(null, 'id', 'parentId')).toEqual([])
  })

  it('buildTree 孤儿节点不丢失，作为根节点保留', () => {
    const withOrphan = [
      ...flat,
      { id: 9, parentId: 999, name: '孤儿' }
    ]
    const tree = buildTree(withOrphan, 'id', 'parentId')
    expect(tree.map((n) => n.name)).toContain('孤儿')
  })

  it('flattenTree 将树展开回平铺列表', () => {
    const tree = buildTree(flat, 'id', 'parentId')
    const list = flattenTree(tree)
    expect(list.map((n) => n.id)).toEqual([1, 2, 4, 3])
  })

  it('collectLeafIds 收集叶子节点 id', () => {
    const tree = buildTree(flat, 'id', 'parentId')
    expect(collectLeafIds(tree)).toEqual([4, 3])
  })
})

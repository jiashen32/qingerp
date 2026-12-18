import { describe, it, expect, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { setActivePinia, createPinia } from 'pinia'
import { useUserStore } from '@/stores/user'
import hasPerm from '@/directives/hasPerm'

const Host = {
  template: '<div><button v-hasPerm="need" class="btn">操作</button></div>',
  props: ['need']
}

describe('directives/hasPerm', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('无权限时 mounted 移除元素', () => {
    const store = useUserStore()
    store.perms = []
    const wrapper = mount(Host, {
      props: { need: 'purchase:order:audit' },
      global: { directives: { hasPerm } }
    })
    expect(wrapper.find('.btn').exists()).toBe(false)
  })

  it('有权限时保留元素', () => {
    const store = useUserStore()
    store.perms = ['purchase:order:audit']
    const wrapper = mount(Host, {
      props: { need: 'purchase:order:audit' },
      global: { directives: { hasPerm } }
    })
    expect(wrapper.find('.btn').exists()).toBe(true)
  })

  it('ADMIN 角色通配保留元素', () => {
    const store = useUserStore()
    store.roles = ['ADMIN']
    const wrapper = mount(Host, {
      props: { need: 'any:perm:code' },
      global: { directives: { hasPerm } }
    })
    expect(wrapper.find('.btn').exists()).toBe(true)
  })
})

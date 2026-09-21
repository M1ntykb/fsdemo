import type { Directive, DirectiveBinding } from 'vue'
import { hasPermi } from '../utils/permission'

/**
 * v-hasPermi — RuoYi plus-ui-ts: remove DOM node when lacking permission.
 * Usage: v-hasPermi="['system:user:add']" or v-hasPermi="'system:user:add'"
 */
function check(el: HTMLElement, binding: DirectiveBinding) {
  const value = binding.value as string | string[] | undefined
  if (value === undefined || value === null || value === '') {
    throw new Error('v-hasPermi requires a permission code string or string[]')
  }
  if (!hasPermi(value)) {
    el.parentNode?.removeChild(el)
  }
}

const hasPermiDirective: Directive = {
  mounted(el, binding) {
    check(el as HTMLElement, binding)
  },
}

export default hasPermiDirective

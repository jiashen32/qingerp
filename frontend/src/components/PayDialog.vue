<template>
  <el-dialog
    :model-value="modelValue"
    :title="dialogTitle"
    width="480px"
    destroy-on-close
    @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <div class="pay-summary">
      <span>{{ type === 'receipt' ? '收款' : '付款' }}单号：<strong>{{ orderNo || '—' }}</strong></span>
      <span class="pay-max">
        {{ type === 'receipt' ? '未收金额' : '未付金额' }}：
        <strong class="num">{{ fmtMoney(maxAmount) }}</strong>
      </span>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
      <el-form-item :label="type === 'receipt' ? '收款金额' : '付款金额'" prop="amount">
        <el-input-number
          v-model="form.amount"
          class="pay-amount"
          :min="0.01"
          :precision="2"
          :step="1"
          controls-position="right"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item :label="type === 'receipt' ? '收款日期' : '付款日期'" prop="payDate">
        <el-date-picker
          v-model="form.payDate"
          type="date"
          value-format="YYYY-MM-DD"
          :disabled-date="disabledFuture"
          placeholder="选择日期"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="方式" prop="method">
        <el-select v-model="form.method" placeholder="请选择方式" style="width: 100%">
          <el-option v-for="m in METHODS" :key="m.value" :label="m.label" :value="m.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="备注" prop="remark">
        <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" placeholder="备注" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" class="pay-submit-btn" :loading="saving" @click="submit">确认{{ type === 'receipt' ? '收款' : '付款' }}</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { fmtMoney } from '@/utils/format'

/**
 * 收付款登记弹窗。
 * - `type`: 'pay' 付款（采购单）| 'receipt' 收款（销售单）
 * - `maxAmount`: 未付/未收金额，表单金额不得超过该值
 * - `submitFn`: 提交函数 `(payload) => Promise`，由调用方注入（payPurOrder / receiptSalOrder）
 */
const props = defineProps({
  /** 是否显示 */
  modelValue: { type: Boolean, default: false },
  /** 类型：pay 付款 | receipt 收款 */
  type: { type: String, default: 'pay', validator: (v) => ['pay', 'receipt'].includes(v) },
  /** 关联单据ID */
  orderId: { type: [Number, String], default: null },
  /** 关联单号（展示用） */
  orderNo: { type: String, default: '' },
  /** 未付/未收金额上限 */
  maxAmount: { type: [Number, String], default: 0 },
  /** 提交函数 */
  submitFn: { type: Function, default: null }
})

const emit = defineEmits(['update:modelValue', 'success'])

/** 支付方式选项（与后端 PaymentType.methodLabel 一致） */
const METHODS = [
  { value: 1, label: '现金' },
  { value: 2, label: '银行转账' },
  { value: 3, label: '微信' },
  { value: 4, label: '支付宝' },
  { value: 5, label: '其他' }
]

const formRef = ref(null)
const saving = ref(false)

/** 弹窗标题 */
const dialogTitle = computed(() => (props.type === 'receipt' ? '登记收款' : '登记付款'))

/** 金额上限（数值） */
const maxAmountNumber = computed(() => {
  const n = Number(props.maxAmount)
  return Number.isFinite(n) ? Math.round(n * 100) / 100 : 0
})

/** 表单数据 */
const form = reactive({
  amount: null,
  payDate: dayjs().format('YYYY-MM-DD'),
  method: 1,
  remark: ''
})

/** 金额校验：必填、> 0、不超过未付/未收金额 */
function validateAmount(rule, value, callback) {
  if (value === null || value === undefined || value === '') {
    callback(new Error('请输入金额'))
    return
  }
  const n = Number(value)
  if (!Number.isFinite(n) || n <= 0) {
    callback(new Error('金额必须大于 0'))
    return
  }
  if (n > maxAmountNumber.value + 1e-9) {
    callback(new Error(`金额不能超过${props.type === 'receipt' ? '未收' : '未付'}金额 ${fmtMoney(maxAmountNumber.value)}`))
    return
  }
  callback()
}

/** 校验规则 */
const rules = {
  amount: [{ validator: validateAmount, trigger: 'change' }],
  payDate: [{ required: true, message: '请选择日期', trigger: 'change' }],
  method: [{ required: true, message: '请选择方式', trigger: 'change' }]
}

/** 禁止选择未来日期 */
function disabledFuture(date) {
  return dayjs(date).isAfter(dayjs(), 'day')
}

// 打开时重置表单，默认金额取未付/未收金额
watch(
  () => props.modelValue,
  (visible) => {
    if (visible) {
      form.amount = maxAmountNumber.value > 0 ? maxAmountNumber.value : null
      form.payDate = dayjs().format('YYYY-MM-DD')
      form.method = 1
      form.remark = ''
    }
  }
)

/** 提交收付款 */
async function submit() {
  if (!formRef.value || saving.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  if (typeof props.submitFn !== 'function') return
  saving.value = true
  try {
    await props.submitFn({
      amount: Number(form.amount),
      payDate: form.payDate,
      method: form.method,
      remark: form.remark || null
    })
    ElMessage.success(props.type === 'receipt' ? '收款登记成功' : '付款登记成功')
    emit('update:modelValue', false)
    emit('success')
  } catch (e) {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

defineExpose({ submit })
</script>

<style scoped>
.pay-summary {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 12px;
  margin-bottom: 14px;
  background: var(--lr-primary-soft);
  border-radius: var(--lr-radius-sm);
  font-size: 13px;
}

.pay-max strong {
  color: var(--lr-primary);
  font-size: 15px;
}
</style>

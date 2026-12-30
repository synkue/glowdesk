export function money(v: any, withSymbol = true) {
  const n = Number(v || 0)
  const s = n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
  return withSymbol ? '¥' + s : s
}

export function num(v: any, digits = 2) {
  return Number(v || 0).toFixed(digits)
}

export function fmtDateTime(v?: string) {
  if (!v) return '-'
  return String(v).replace('T', ' ').slice(0, 16)
}

export function fmtDate(v?: string) {
  if (!v) return '-'
  return String(v).slice(0, 10)
}

export function todayStr(offsetDays = 0) {
  const d = new Date()
  d.setDate(d.getDate() + offsetDays)
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

export const ORDER_STATUS: Record<string, { label: string; type: string }> = {
  HOLD: { label: '挂单', type: 'info' },
  UNPAID: { label: '待收款', type: 'warning' },
  PAID: { label: '已收款', type: 'success' },
  PARTIAL_REFUNDED: { label: '部分退款', type: 'warning' },
  REFUNDED: { label: '已退款', type: 'danger' },
  CANCELLED: { label: '已取消', type: 'info' },
}

export const APPOINTMENT_STATUS: Record<string, { label: string; type: string }> = {
  PENDING: { label: '待确认', type: 'warning' },
  CONFIRMED: { label: '已确认', type: 'primary' },
  ARRIVED: { label: '已到店', type: 'success' },
  IN_SERVICE: { label: '服务中', type: 'success' },
  COMPLETED: { label: '已完成', type: 'info' },
  CANCELLED: { label: '已取消', type: 'danger' },
  NO_SHOW: { label: '未到店', type: 'danger' },
}

export const REFUND_STATUS: Record<string, { label: string; type: string }> = {
  PENDING: { label: '待审核', type: 'warning' },
  APPROVED: { label: '已通过', type: 'primary' },
  REJECTED: { label: '已驳回', type: 'danger' },
  SUCCESS: { label: '已退款', type: 'success' },
}

export const CARD_TYPE: Record<string, string> = {
  STORED_VALUE: '储值卡',
  TIMES: '次卡',
  PACKAGE: '套餐卡',
}

export const CARD_STATUS: Record<string, { label: string; type: string }> = {
  ACTIVE: { label: '正常', type: 'success' },
  FROZEN: { label: '已冻结', type: 'warning' },
  EXPIRED: { label: '已过期', type: 'info' },
  REFUNDED: { label: '已退卡', type: 'danger' },
}

export const CHANNEL: Record<string, string> = {
  CASH: '现金',
  WECHAT: '微信',
  ALIPAY: '支付宝',
  BANK_CARD: '银行卡',
  MEMBER_BALANCE: '会员余额',
  TIMES_CARD: '次卡核销',
}

export const TASK_TYPE: Record<string, string> = {
  AFTER_SERVICE: '售后回访',
  BIRTHDAY: '生日关怀',
  SLEEP: '沉睡唤醒',
  CARD_EXPIRE: '卡券到期',
  NO_SHOW: '未到店回访',
  MANUAL: '手动任务',
}

export const TASK_STATUS: Record<string, { label: string; type: string }> = {
  PENDING: { label: '待处理', type: 'warning' },
  DONE: { label: '已完成', type: 'success' },
  CANCELLED: { label: '已取消', type: 'info' },
}

export const TX_TYPE: Record<string, string> = {
  RECHARGE: '充值',
  GIFT: '赠送',
  CONSUME: '消费扣款',
  REFUND: '消费退款',
  RECHARGE_REFUND: '退卡退款',
  ADJUST: '手工调整',
  EXPIRE: '过期',
  TRANSFER: '转移',
  TIMES_DEDUCT: '次卡核销',
  TIMES_REFUND: '次卡返还',
}

export const STOCK_RECORD: Record<string, string> = {
  PURCHASE_IN: '采购入库',
  PURCHASE_CANCEL: '采购取消',
  CONSUME: '消费出库',
  REFUND_RETURN: '退款回库',
  ADJUST: '库存调整',
}

export const FOLLOW_TYPE: Record<string, string> = {
  PHONE: '电话',
  WECHAT: '微信',
  SMS: '短信',
  VISIT: '到店',
  OTHER: '其他',
}

export const LEAD_TYPES: Record<string, string> = {}

export function levelColor(lv: any) {
  return lv?.color || '#6d5efc'
}

export interface LabelMeta {
  label: string
  tip: string
}

const DICT: Record<string, LabelMeta> = {
  ACTIVE: { label: '正常生效', tip: '当前状态正常有效' },
  DISABLED: { label: '已停用', tip: '账号或记录已停用' },
  SUBMITTED: { label: '待审核', tip: '已提交至公司后台，等待审核客户归属' },
  PENDING: { label: '审核中', tip: '正在等待管理员审核处理' },
  APPROVED: { label: '已批准归属', tip: '报备已审核通过，客户已进入保护期' },
  REJECTED: { label: '已驳回', tip: '报备未通过审核，请查看原因说明' },
  CONFLICT: { label: '撞单待核查', tip: '系统检测到已有相似客户，等待公司人工核查' },
  LEAD_PROTECTED: { label: '线索保护期', tip: '报备成功后享有线索保护期，防撞单' },
  OPP_PROTECTED: { label: '商机保护期', tip: '已进入商机跟进阶段，保护期已延长' },
  DEAL_BOUND: { label: '成交长期绑定', tip: '已成交客户，长期绑定归属您名下' },
  RELEASED: { label: '已释放公海', tip: '超期未推进已释放回公司公海' },
  UNPAID: { label: '待回款', tip: '客户尚未支付货款，回款后将按比例释放佣金' },
  PARTIAL: { label: '部分回款', tip: '客户已部分回款，对应比例佣金已释放' },
  FULL: { label: '已全额回款', tip: '客户已结清全部货款，全部佣金已按规则释放' },
  CONFIRMED: { label: '已确认生效', tip: '订单已确认并锁定您的归属与佣金费率快照' },
  DRAFT: { label: '草稿', tip: '订单尚未正式确认' },
  REQUESTED: { label: '待财务审核', tip: '提现申请已提交，对应余额已冻结待审' },
  PENDING_REVIEW: { label: '待财务审核', tip: '提现申请已提交，对应余额已冻结待审' },
  PAYMENT_PENDING: { label: '审核通过·待打款', tip: '财务已批准，等待出纳线下银行转账' },
  PAYMENT_REVIEW: { label: '打款复核中', tip: '财务正在复核转账信息' },
  PAID: { label: '已打款到账', tip: '公司已完成线下银行转账并登记凭证' },
  CANCELLED: { label: '已撤回', tip: '您已主动撤回提现申请，冻结金额已退回可提现余额' },
  VERIFIED: { label: '已核验可用', tip: '该银行账户已通过财务核验，可直接用于提现' },
  RECEIPT_COMMISSION: { label: '回款释放佣金', tip: '客户回款确认后按比例计提的销售佣金' },
  MENTOR_SERVICE_FEE: { label: '一级培育服务费', tip: '直推培育伙伴回款时，由公司激励池额外发放的服务费' },
  TIER_BONUS: { label: '月度阶梯冲刺奖', tip: '当月累计回款达标后由公司额外发放的冲刺奖金' },
  SETTLEMENT_RELEASE: { label: '月度结算释放', tip: '月度结算通过后，待结算佣金转入可提现余额' },
  WITHDRAWAL_FREEZE: { label: '提现冻结', tip: '申请提现时临时冻结的佣金金额' },
  WITHDRAWAL_PAY: { label: '提现已付款', tip: '财务线下转账完成后正式核销的提现金额' }
}

export function zhLabel(code?: string | null, fallback = '—'): string {
  if (!code) return fallback
  return DICT[code]?.label ?? code
}

export function zhTip(code?: string | null): string {
  if (!code) return ''
  return DICT[code]?.tip ?? ''
}

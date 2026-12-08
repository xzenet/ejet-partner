export interface LabelMeta {
  label: string
  tip: string
}

const DICT: Record<string, LabelMeta> = {
  // 角色
  admin: { label: '系统管理员', tip: '拥有平台全模块管理、配置、审批与审计权限' },
  sales: { label: '公司销售', tip: '负责客户跟进、订单创建与销售协同' },
  finance: { label: '财务人员', tip: '负责回款确认、结算审批、提现双审与对账' },
  auditor: { label: '只读审计', tip: '仅可查阅复式账本与操作审计日志，不可修改业务数据' },
  partner: { label: '渠道伙伴', tip: '外部渠道合作业务员/企业渠道商' },

  // 通用状态
  ACTIVE: { label: '正常启用', tip: '当前处于生效/启用状态，可正常参与业务' },
  DISABLED: { label: '已停用', tip: '已停用并强制下线，无法登录或参与新业务' },
  DRAFT: { label: '草稿', tip: '尚未确认或发布，不产生正式财务/佣金影响' },
  PUBLISHED: { label: '已发布生效', tip: '已正式发布并参与订单佣金计算匹配' },
  RETIRED: { label: '已退役归档', tip: '已被新版本替代，仅保留历史快照溯源' },
  CONFIRMED: { label: '已确认', tip: '已正式确认并锁定快照或入账生效' },
  PREVIEW: { label: '待确认预览', tip: '结算批次已生成预览，需财务确认后释放至可提现余额' },

  // 报备与审批状态
  SUBMITTED: { label: '待审核', tip: '伙伴已提交客户报备，等待后台审核归属' },
  PENDING: { label: '待处理', tip: '等待管理员或财务进一步审核处理' },
  APPROVED: { label: '已批准', tip: '审核通过，已生效' },
  REJECTED: { label: '已驳回', tip: '审核未通过，已退回并记录原因' },
  CONFLICT: { label: '疑似撞单冲突', tip: 'HMAC 防重检测到已有相似客户归属，需人工核查判定' },
  VERIFIED: { label: '已核验', tip: '收款银行账户已通过实名与财务核验，可用于提现' },

  // 客户保护阶段
  LEAD_PROTECTED: { label: '线索保护期', tip: '报备批准后进入线索保护期，防止其他渠道抢单' },
  OPP_PROTECTED: { label: '商机保护期', tip: '已立项跟进，享受延长商机独占保护期' },
  DEAL_BOUND: { label: '成交长期绑定', tip: '已成交回款客户，长期绑定归属当前伙伴' },
  RELEASED: { label: '已释放公海', tip: '超期未跟进已自动释放回公司公海池' },

  // 合伙人职级（默认普通 / 50万铜牌 / 100万银牌 / 200万金牌）
  NORMAL: { label: '普通伙伴', tip: '默认初始级别（累计回款 0 元起），可享受基础佣金政策' },
  BRONZE: { label: '铜牌伙伴', tip: '累计回款 50 万元以上自动晋升，享有铜牌专属佣金与更高报备额度' },
  SILVER: { label: '银牌伙伴', tip: '累计回款 100 万元以上自动晋升，享有银牌专属佣金与冲刺奖资格' },
  GOLD: { label: '金牌伙伴', tip: '累计回款 200 万元以上自动晋升，享有最高级别专属佣金与优先支持' },
  CITY_PARTNER: { label: '城市合伙人', tip: '特邀/自定义高阶合伙人职级' },

  // 伙伴类型
  INDIVIDUAL: { label: '个人业务员', tip: '以自然人身份合作的外部渠道销售伙伴' },
  ENTERPRISE: { label: '企业渠道商', tip: '以法人公司主体签约合作的渠道代理商' },

  // 佣金规则适用维度（8 级优先级）
  PARTNER_PRODUCT: { label: '伙伴+指定产品', tip: '优先级 1（最高）：针对指定伙伴与单个产品的特批佣金费率' },
  PARTNER_CATEGORY: { label: '伙伴+产品类别', tip: '优先级 2：针对指定伙伴与某类产品的专属佣金政策' },
  PARTNER_DEFAULT: { label: '伙伴默认规则', tip: '优先级 3：该伙伴未命中前两级时的默认佣金费率' },
  RANK_PRODUCT: { label: '伙伴级别+指定产品', tip: '优先级 4：按渠道伙伴级别（普通/铜牌/银牌/金牌）+ 指定产品定制的佣金费率' },
  RANK_CATEGORY: { label: '伙伴级别+产品类别', tip: '优先级 5：按渠道伙伴级别 + 产品类别（电脑硬件/服务器/软件/系统集成/广告等）定制的佣金费率' },
  RANK_DEFAULT: { label: '伙伴级别默认', tip: '优先级 6：按渠道伙伴级别（默认普通/50万铜牌/100万银牌/200万金牌）设定的通用费率' },
  CATEGORY_DEFAULT: { label: '产品类别默认', tip: '优先级 7：按产品类别设定的标准佣金费率' },
  PLATFORM_DEFAULT: { label: '平台全局默认', tip: '优先级 8（兜底）：所有未单独配置时的全局兜底费率' },

  // 计提模式
  FIXED_RATE: { label: '按成交额固定比例', tip: '佣金 = 成交基数 × 费率' },
  GROSS_PROFIT_RATE: { label: '按毛利/净利分成', tip: '佣金 = (成交额 - 内部成本) × 有效费率（支持毛利率红线保护）' },

  // 计佣口径
  TAX_INCLUDED: { label: '含税成交额', tip: '按合同含税总金额作为计佣基数' },
  TAX_EXCLUDED: { label: '未税成交额', tip: '按扣除增值税后的净额作为计佣基数' },

  // 提现状态
  REQUESTED: { label: '待财务初审', tip: '伙伴已提交提现申请并冻结余额，等待财务审核' },
  PENDING_REVIEW: { label: '待财务初审', tip: '伙伴已提交提现申请并冻结余额，等待财务审核' },
  PAYMENT_PENDING: { label: '待出纳打款', tip: '财务初审已通过，等待出纳线下转账并登记凭证（审付分离）' },
  PAYMENT_REVIEW: { label: '打款复核中', tip: '存在异常或大额风控，冻结中待二次复核' },
  PAID: { label: '已打款完成', tip: '线下银行转账已完成并登记交易流水凭证' },
  CANCELLED: { label: '已撤回取消', tip: '伙伴主动撤回申请，冻结余额已退回可提现账户' },

  // 账本业务类型
  RECEIPT_COMMISSION: { label: '回款释放佣金', tip: '客户回款确认后，按回款比例自动释放至待结算/可提现账户' },
  MENTOR_SERVICE_FEE: { label: '一级培育服务费', tip: '合规 1 级直推培育奖励，由公司激励池单独出资，不扣减下级佣金' },
  TIER_BONUS: { label: '月度阶梯冲刺奖', tip: '月度累计回款达标后由公司额外发放的阶梯奖金' },
  SETTLEMENT_RELEASE: { label: '月度结算释放', tip: '月度结算审批通过，佣金从待结算转入可提现余额' },
  WITHDRAWAL_FREEZE: { label: '提现申请冻结', tip: '提交提现时从可提现余额划入冻结账户' },
  WITHDRAWAL_PAY: { label: '提现打款核销', tip: '出纳登记付款凭证后，冻结余额正式转为累计已付' },
  PROJECT_SETTLE_ADJ: { label: '项目决算调账', tip: '系统集成项目验收决算后按实际成本进行的佣金调账' },
  REFUND_CLAWBACK: { label: '退款佣金冲回', tip: '客户发生退款时按比例冲减已计提佣金' },

  // 复式账本账户桶
  SOURCE: { label: '公司资金池', tip: '公司佣金与激励发放源账户' },
  AVAILABLE: { label: '可提现账户', tip: '已完成结算、伙伴可随时申请提现的余额' },
  FROZEN: { label: '提现冻结账户', tip: '提现审批与打款期间临时锁定的余额' },
  RECOVERY: { label: '退款待抵扣', tip: '历史订单退款产生的待从后续佣金中抵扣的金额' },
  DEDUCTION: { label: '税费/扣减项', tip: '代扣个税或协议约定扣减项' },

  // 审计动作
  ORDER_CONFIRM: { label: '确认订单锁快照', tip: '订单正式确认并锁定伙伴归属与佣金费率快照' },
  RECEIPT_CONFIRM: { label: '财务确认回款', tip: '财务核实银行到账并触发按比例佣金计提' },
  PARTNER_CREATE: { label: '新建渠道伙伴', tip: '后台创建新渠道伙伴及登录账号' },
  PARTNER_UPDATE: { label: '编辑伙伴资料', tip: '修改伙伴编码、名称、职级、风控或重置密码' },
  PARTNER_STATUS_CHANGE: { label: '变更伙伴状态', tip: '启用或停用渠道伙伴账号' },
  SALES_ORDER: { label: '销售订单', tip: '渠道销售合同与订单对象' },
  RECEIPT: { label: '客户回款单', tip: '财务登记的客户银行回款凭证' }
}

export function zhLabel(code?: string | null, fallback = '—'): string {
  if (!code) return fallback
  return DICT[code]?.label ?? code
}

export function zhTip(code?: string | null): string {
  if (!code) return ''
  return DICT[code]?.tip ?? ''
}

export function zhRoles(roles?: string[]): string {
  if (!roles || !roles.length) return '未知角色'
  return roles.map((r) => zhLabel(r, r)).join(' / ')
}

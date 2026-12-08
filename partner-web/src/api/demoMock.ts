import type { InternalAxiosRequestConfig, AxiosResponse } from 'axios'

const PARTNERS: Record<string, {
  id: number
  password: string
  displayName: string
  code: string
  type: string
  rankCode: string
  rankName: string
  status: string
  riskFrozen: boolean
  referrerName: string
  maxClaims: number
}> = {
  partner_a: {
    id: 1,
    password: 'PartnerA@2026!',
    displayName: '[DEMO] 张明远',
    code: 'PRT-DEMO-A',
    type: 'INDIVIDUAL',
    rankCode: 'GOLD',
    rankName: '金牌伙伴',
    status: 'ACTIVE',
    riskFrozen: false,
    referrerName: '无（直属公司）',
    maxClaims: 30
  },
  partner_b: {
    id: 2,
    password: 'PartnerB@2026!',
    displayName: '[DEMO] 李思齐',
    code: 'PRT-DEMO-B',
    type: 'COMPANY',
    rankCode: 'SILVER',
    rankName: '银牌伙伴',
    status: 'ACTIVE',
    riskFrozen: false,
    referrerName: '[DEMO] 张明远 (PRT-DEMO-A)',
    maxClaims: 15
  }
}

let activeUsername = 'partner_a'

const state = {
  available: 18700,
  pending: 12000,
  frozen: 8000,
  paid: 14600,
  recovery: 0,
  deduction: 0,
  mentees: [
    { id: 2, code: 'PRT-DEMO-B', displayName: '[DEMO] 李思齐', type: 'COMPANY', rankCode: 'SILVER', status: 'ACTIVE' },
    { id: 3, code: 'PRT-DEMO-C', displayName: '[DEMO] 陈浩然', type: 'INDIVIDUAL', rankCode: 'BRONZE', status: 'ACTIVE' }
  ],
  customers: [
    { id: 201, customerCode: 'CUST-DEMO-A1', legalName: '[DEMO] 华东智造科技有限公司', industry: '制造业', region: '上海市', status: 'DEAL_BOUND' },
    { id: 202, customerCode: 'CUST-DEMO-A2', legalName: '[DEMO] 星辰数字政务中心', industry: '政企服务', region: '杭州市', status: 'OPP_PROTECTED' }
  ],
  claims: [
    {
      id: 101,
      submittedName: '上海智联工业装备有限公司',
      identityCode: '91310115MA1K388X2P',
      industry: '智能制造',
      region: '上海市',
      contactName: '王建国',
      contactTitle: '信息中心主任',
      contactPhone: '138****6621',
      projectName: '智能产线信创终端与 MES 升级项目',
      productCategory: '系统集成',
      budgetAmount: 650000,
      expectedSignDate: '2027-02',
      demandNote: '计划采购 80 台信创终端及一套产线协同软件',
      status: 'PENDING',
      createdAt: '2026-12-07 10:15:00'
    }
  ],
  orders: [
    { id: 301, orderNo: 'ORD-20261201-001', projectName: '华东智造 AI 算力扩容项目', customerName: '[DEMO] 华东智造科技有限公司', totalAmount: 360000, grossAmount: 360000, receivedAmount: 240000, expectedCommission: 36000, status: 'CONFIRMED', receiptStatus: 'PARTIAL_RECEIVED' }
  ],
  withdrawals: [
    { id: 601, withdrawalNo: 'WDR-20261207-001', amount: 8000, requestedAmount: 8000, status: 'PENDING_REVIEW', state: 'PENDING_REVIEW', accountSnapshotMasked: '中国工商银行 / 张明远 / 6222 **** **** 4455', createdAt: '2026-12-07 15:20:00' }
  ],
  journals: [
    { id: 701, journalNo: 'JRN-20261203-01', bizType: 'RECEIPT_COMMISSION', amount: 24000, createdAt: '2026-12-03 16:41:00', remark: '订单 ORD-20261201-001 回款按比例释放佣金' },
    { id: 703, journalNo: 'JRN-20261205-03', bizType: 'MENTOR_SERVICE_FEE', amount: 2700, createdAt: '2026-12-05 11:13:02', remark: '直接培育伙伴回款 · 公司激励池发放 1.5%' },
    { id: 705, journalNo: 'JRN-20261207-05', bizType: 'WITHDRAWAL_FREEZE', amount: -8000, createdAt: '2026-12-07 15:20:00', remark: '提现申请 WDR-20261207-001 冻结可提现余额' }
  ],
  products: [
    { id: 1, sku: 'EJET-XC-001', name: '[DEMO] EJET 信创桌面终端 X1', spec: '麒麟OS / 16G / 512G SSD', unit: '台', externalPrice: 6000, applicableRate: 0.08, tags: '信创,桌面终端' },
    { id: 2, sku: 'EJET-SRV-002', name: '[DEMO] EJET AI 算力服务器 S8', spec: '双路至强 / 8×GPU / 256G', unit: '台', externalPrice: 180000, applicableRate: 0.1, tags: '服务器,AI算力' },
    { id: 3, sku: 'EJET-AI-004', name: '[DEMO] EJET 企业级 AI 智能体方案', spec: '本地大模型 + 知识库问答', unit: '套', externalPrice: 120000, applicableRate: 0.14, tags: 'AI智能体,解决方案' },
    { id: 4, sku: 'EJET-SW-003', name: '[DEMO] EJET 智能办公协同平台 V3', spec: '私有化部署 / 100并发许可', unit: '套', externalPrice: 40000, applicableRate: 0.12, tags: '自研软件,协同' }
  ],
  payees: [
    { id: 11, accountName: '张明远', holder: '张明远', bankName: '中国工商银行', bank: '中国工商银行', accountNoMasked: '6222 **** **** 4455', accountMasked: '6222 **** **** 4455', status: 'VERIFIED' }
  ]
}

function ok(config: InternalAxiosRequestConfig, data: any): AxiosResponse {
  return { data: { code: 0, message: 'ok', data }, status: 200, statusText: 'OK', headers: {}, config }
}

function fail(config: InternalAxiosRequestConfig, status: number, message: string): Promise<never> {
  return Promise.reject({ response: { status, data: { code: status, message } }, message })
}

export async function partnerDemoAdapter(config: InternalAxiosRequestConfig): Promise<AxiosResponse> {
  const method = (config.method || 'get').toLowerCase()
  const path = (config.url || '').replace(/^\/api\/v1/, '')
  const body = typeof config.data === 'string' ? JSON.parse(config.data || '{}') : (config.data || {})

  if (method === 'post' && path === '/auth/login') {
    const p = PARTNERS[body.username]
    if (!p || p.password !== body.password) {
      return fail(config, 401, '账号或密码错误（演示可用 partner_a / PartnerA@2026!）')
    }
    activeUsername = body.username
    return ok(config, {
      token: 'demo-partner-token-' + body.username,
      user: { id: p.id, username: body.username, displayName: p.displayName, code: p.code, roles: ['partner'] }
    })
  }
  if (method === 'post' && path === '/auth/logout') return ok(config, null)
  if (method === 'post' && path === '/auth/password') {
    if (!body.oldPassword || !body.newPassword || String(body.newPassword).length < 8) {
      return fail(config, 400, '原密码不能为空且新密码长度不少于 8 位')
    }
    return ok(config, { updated: true })
  }

  if (method === 'get' && path === '/partner/dashboard') {
    const me = PARTNERS[activeUsername] || PARTNERS.partner_a
    return ok(config, {
      profile: {
        id: me.id,
        code: me.code,
        displayName: me.displayName,
        username: activeUsername,
        type: me.type,
        status: me.status,
        riskFrozen: me.riskFrozen,
        rankCode: me.rankCode,
        referrerName: me.referrerName
      },
      mentees: activeUsername === 'partner_a' ? state.mentees : [],
      balance: {
        available: state.available,
        pending: state.pending,
        frozen: state.frozen,
        paid: state.paid,
        recovery: state.recovery,
        deduction: state.deduction
      },
      window: { windowStartDay: 5, windowEndDay: 10, isOpenNow: true, minAmount: 100, nextWindowStart: '2027-01-05' },
      awaitingReceiptCommission: 12000,
      totalSalesAmount: 360000,
      totalReceivedAmount: 240000,
      customerCount: state.customers.length,
      orderCount: state.orders.length
    })
  }

  if (method === 'get' && path === '/partner/incentives') {
    const me = PARTNERS[activeUsername] || PARTNERS.partner_a
    return ok(config, {
      currentRank: { rankCode: me.rankCode, rankName: me.rankName, maxActiveClaims: me.maxClaims },
      nextRank: me.rankCode === 'GOLD'
        ? null
        : { rankCode: 'GOLD', rankName: '金牌伙伴', minReceivedSales: 2000000 },
      activeCustomerCount: state.customers.length,
      cumulativeReceivedSales: me.rankCode === 'GOLD' ? 2180000 : 1120000,
      rankProgressPercent: me.rankCode === 'GOLD' ? 100 : 56,
      directMenteeCount: activeUsername === 'partner_a' ? state.mentees.length : 0,
      mentorFeeRate: 0.015
    })
  }

  if (method === 'get' && path === '/partner/customers') return ok(config, state.customers)
  if (method === 'get' && path === '/partner/claims') return ok(config, state.claims)
  if (method === 'post' && path === '/partner/claims') {
    const item = {
      id: Date.now(),
      submittedName: body.submittedName,
      identityCode: body.identityCode || '',
      industry: body.industry || '通用行业',
      region: body.region || '—',
      contactName: body.contactName || '',
      contactTitle: body.contactTitle || '',
      contactPhone: body.contactPhone ? body.contactPhone.replace(/^(\d{3})\d{4}(\d+)/, '$1****$2') : '',
      projectName: body.projectName || '',
      productCategory: body.productCategory || '',
      budgetAmount: body.budgetAmount ? Number(body.budgetAmount) : null,
      expectedSignDate: body.expectedSignDate || '',
      demandNote: body.demandNote || '',
      status: 'PENDING',
      createdAt: new Date().toISOString().slice(0, 19).replace('T', ' ')
    }
    state.claims.unshift(item)
    return ok(config, { claim: item, notice: '报备已提交，等待管理员审核', duplicateWarning: false })
  }

  if (method === 'get' && path === '/partner/orders') return ok(config, state.orders)
  if (method === 'get' && /\/partner\/orders\/\d+\/timeline/.test(path)) {
    return ok(config, {
      orderNo: 'ORD-20261201-001',
      totalAmount: 360000,
      receivedAmount: 240000,
      expectedCommission: 36000,
      events: [
        { time: '2026-12-01 11:00', title: '订单确认并锁定佣金快照', detail: '锁定伙伴张明远，费率 10%' },
        { time: '2026-12-03 16:40', title: '客户首期回款 ¥240,000.00', detail: '按回款比例 66.67% 释放佣金 ¥24,000.00' },
        { time: '2026-12-06 09:00', title: '月度结算审批完成', detail: '佣金转入可提现余额' }
      ]
    })
  }

  if (method === 'get' && path === '/partner/withdrawals') return ok(config, state.withdrawals)
  if (method === 'post' && path === '/partner/withdrawals') {
    const amt = Number(body.amount || 0)
    if (amt <= 0 || amt > state.available) return fail(config, 400, '提现金额超出当前可提现余额')
    state.available -= amt
    state.frozen += amt
    const w = { id: Date.now(), withdrawalNo: 'WDR-DEMO-' + Date.now().toString().slice(-4), amount: amt, status: 'PENDING_REVIEW', createdAt: new Date().toISOString().slice(0, 19).replace('T', ' ') }
    state.withdrawals.unshift(w)
    return ok(config, w)
  }
  if (method === 'post' && /\/partner\/withdrawals\/\d+\/cancel/.test(path)) {
    const id = Number(path.split('/')[3])
    const w = state.withdrawals.find((x) => x.id === id)
    if (w && w.status === 'PENDING_REVIEW') {
      w.status = 'CANCELLED'
      state.frozen = Math.max(0, state.frozen - w.amount)
      state.available += w.amount
    }
    return ok(config, w)
  }

  if (method === 'get' && path === '/partner/commissions') return ok(config, state.journals)
  if (method === 'get' && path === '/partner/products') return ok(config, state.products)
  if (method === 'get' && path === '/partner/payees') return ok(config, state.payees)
  if (method === 'post' && path === '/partner/payees') {
    const raw = String(body.account || '').trim()
    const masked = raw.length >= 8 ? raw.slice(0, 4) + ' **** **** ' + raw.slice(-4) : '****'
    const p = {
      id: Date.now(),
      accountName: body.holder || '新户名',
      holder: body.holder || '新户名',
      bankName: body.bank || '中国银行',
      bank: body.bank || '中国银行',
      accountNoMasked: masked,
      accountMasked: masked,
      status: 'PENDING'
    }
    state.payees.unshift(p)
    return ok(config, p)
  }
  if (method === 'post' && /\/partner\/customers\/\d+\/renew-protection/.test(path)) {
    return ok(config, { renewed: true })
  }
  if (method === 'get' && path === '/partner/notifications') {
    return ok(config, [
      { id: 1, title: '佣金已释放到账', content: '订单 ORD-20261201-001 客户回款确认，按比例释放佣金 ¥24,000.00', readFlag: 0, createdAt: '2026-12-06 09:05:00' },
      { id: 2, title: '一级培育服务费发放', content: '您直推培育的伙伴李思齐完成回款，公司激励池已发放服务费 ¥2,700.00', readFlag: 0, createdAt: '2026-12-05 11:15:00' }
    ])
  }
  if (method === 'post' && /\/partner\/notifications\/\d+\/read/.test(path)) {
    return ok(config, { read: true })
  }

  return ok(config, {})
}

import type { InternalAxiosRequestConfig, AxiosResponse } from 'axios'

const USERS: Record<string, { password: string; displayName: string; roles: string[] }> = {
  admin: { password: 'Admin@2026!', displayName: '陈总（管理员）', roles: ['admin'] },
  sales1: { password: 'Sales@2026!', displayName: '林销售（公司销售）', roles: ['sales'] },
  finance1: { password: 'Finance@2026!', displayName: '赵审核（财务审核）', roles: ['finance'] },
  finance2: { password: 'Finance@2026!', displayName: '钱出纳（财务付款）', roles: ['finance'] },
  auditor1: { password: 'Audit@2026!', displayName: '孙审计（只读审计）', roles: ['auditor'] }
}

const state = {
  partners: [
    { id: 1, userId: 10, username: 'partner_a', code: 'PRT-DEMO-A', displayName: '[DEMO] 张明远', type: 'INDIVIDUAL', rankCode: 'GOLD', riskFrozen: false, referrerPartnerId: null, status: 'ACTIVE', createdAt: '2026-10-01 09:00:00' },
    { id: 2, userId: 11, username: 'partner_b', code: 'PRT-DEMO-B', displayName: '[DEMO] 李思齐', type: 'ENTERPRISE', rankCode: 'SILVER', riskFrozen: false, referrerPartnerId: 1, status: 'ACTIVE', createdAt: '2026-10-15 14:30:00' }
  ],
  claims: [
    {
      id: 101,
      partnerId: 1,
      applicantPartnerId: 1,
      submittedName: '上海智联工业装备有限公司',
      industry: '智能制造',
      region: '上海市',
      contactName: '王建国',
      contactTitle: '信息中心主任',
      projectName: '智能产线信创终端与 MES 升级项目',
      productCategory: '系统集成',
      budgetAmount: 650000,
      expectedSignDate: '2027-02',
      demandNote: '计划采购 80 台信创终端及一套产线协同软件',
      status: 'PENDING',
      createdAt: '2026-12-07 10:15:00'
    },
    {
      id: 102,
      partnerId: 2,
      applicantPartnerId: 2,
      submittedName: '深圳前海云算科技有限公司',
      industry: '算力中心',
      region: '深圳市',
      contactName: '陈海燕',
      contactTitle: '采购总监',
      projectName: 'AI 算力集群一期扩容项目',
      productCategory: '服务器',
      budgetAmount: 1800000,
      expectedSignDate: '2027-01',
      demandNote: '需要 10 台 8 卡 GPU 算力服务器及机房部署',
      status: 'APPROVED',
      createdAt: '2026-12-06 14:20:00'
    }
  ],
  customers: [
    { id: 201, customerCode: 'CUST-DEMO-A1', legalName: '[DEMO] 华东智造科技有限公司', industry: '制造业', region: '上海市', partnerId: 1, protectionStage: 'DEAL_BOUND', status: 'ACTIVE' },
    { id: 202, customerCode: 'CUST-DEMO-A2', legalName: '[DEMO] 星辰数字政务中心', industry: '政企服务', region: '杭州市', partnerId: 1, protectionStage: 'OPP_PROTECTED', status: 'ACTIVE' },
    { id: 203, customerCode: 'CUST-DEMO-B1', legalName: '[DEMO] 南方能源集团信息部', industry: '能源电力', region: '深圳市', partnerId: 2, protectionStage: 'DEAL_BOUND', status: 'ACTIVE' }
  ],
  categories: [
    { id: 1, name: '电脑硬件', sortOrder: 1, status: 'ACTIVE' },
    { id: 2, name: '服务器', sortOrder: 2, status: 'ACTIVE' },
    { id: 3, name: '软件', sortOrder: 3, status: 'ACTIVE' },
    { id: 4, name: '系统集成', sortOrder: 4, status: 'ACTIVE' },
    { id: 5, name: '广告', sortOrder: 5, status: 'ACTIVE' }
  ],
  ranks: [
    { rankCode: 'NORMAL', rankName: '普通伙伴', minReceivedSales: 0, maxActiveClaims: 15, leadProtectDays: 30, oppProtectDays: 180, sortOrder: 1 },
    { rankCode: 'BRONZE', rankName: '铜牌伙伴', minReceivedSales: 500000, maxActiveClaims: 30, leadProtectDays: 45, oppProtectDays: 240, sortOrder: 2 },
    { rankCode: 'SILVER', rankName: '银牌伙伴', minReceivedSales: 1000000, maxActiveClaims: 60, leadProtectDays: 60, oppProtectDays: 300, sortOrder: 3 },
    { rankCode: 'GOLD', rankName: '金牌伙伴', minReceivedSales: 2000000, maxActiveClaims: 120, leadProtectDays: 90, oppProtectDays: 365, sortOrder: 4 }
  ],
  products: [
    { id: 1, sku: 'EJET-XC-001', name: '[DEMO] EJET 信创桌面终端 X1', categoryId: 1, unit: '台', externalPrice: 6000, internalCost: 4300, status: 'ACTIVE' },
    { id: 2, sku: 'EJET-SRV-002', name: '[DEMO] EJET AI 算力服务器 S8', categoryId: 2, unit: '台', externalPrice: 180000, internalCost: 138000, status: 'ACTIVE' },
    { id: 3, sku: 'EJET-SW-003', name: '[DEMO] EJET 智能办公协同平台 V3', categoryId: 3, unit: '套', externalPrice: 40000, internalCost: 12000, status: 'ACTIVE' },
    { id: 4, sku: 'EJET-SI-004', name: '[DEMO] EJET 智慧园区系统集成方案', categoryId: 4, unit: '项', externalPrice: 320000, internalCost: 180000, status: 'ACTIVE' },
    { id: 5, sku: 'EJET-AD-005', name: '[DEMO] EJET 政企全媒体广告投放包', categoryId: 5, unit: '期', externalPrice: 50000, internalCost: 22000, status: 'ACTIVE' }
  ],
  rules: [
    { id: 1, ruleId: 'RULE-GOLD-SW', code: 'RULE-GOLD-SW', scope: 'RANK_CATEGORY', partnerId: null, rankCode: 'GOLD', categoryId: 3, productId: null, rate: 0.15, basisType: 'TAX_INCLUDED', calcMode: 'FIXED_RATE', status: 'PUBLISHED' },
    { id: 2, ruleId: 'RULE-RANK-GOLD', code: 'RULE-RANK-GOLD', scope: 'RANK_DEFAULT', partnerId: null, rankCode: 'GOLD', categoryId: null, productId: null, rate: 0.10, basisType: 'TAX_INCLUDED', calcMode: 'FIXED_RATE', status: 'PUBLISHED' },
    { id: 3, ruleId: 'RULE-RANK-SILVER', code: 'RULE-RANK-SILVER', scope: 'RANK_DEFAULT', partnerId: null, rankCode: 'SILVER', categoryId: null, productId: null, rate: 0.08, basisType: 'TAX_INCLUDED', calcMode: 'FIXED_RATE', status: 'PUBLISHED' },
    { id: 4, ruleId: 'RULE-RANK-BRONZE', code: 'RULE-RANK-BRONZE', scope: 'RANK_DEFAULT', partnerId: null, rankCode: 'BRONZE', categoryId: null, productId: null, rate: 0.06, basisType: 'TAX_INCLUDED', calcMode: 'FIXED_RATE', status: 'PUBLISHED' },
    { id: 5, ruleId: 'RULE-CAT-HW', code: 'RULE-CAT-HW', scope: 'CATEGORY_DEFAULT', partnerId: null, rankCode: null, categoryId: 1, productId: null, rate: 0.03, basisType: 'TAX_INCLUDED', calcMode: 'FIXED_RATE', status: 'PUBLISHED' },
    { id: 6, ruleId: 'RULE-CAT-AD', code: 'RULE-CAT-AD', scope: 'CATEGORY_DEFAULT', partnerId: null, rankCode: null, categoryId: 5, productId: null, rate: 0.08, basisType: 'TAX_INCLUDED', calcMode: 'FIXED_RATE', status: 'PUBLISHED' },
    { id: 7, ruleId: 'RULE-PLAT-DEF', code: 'RULE-PLAT-DEF', scope: 'PLATFORM_DEFAULT', partnerId: null, rankCode: null, categoryId: null, productId: null, rate: 0.05, basisType: 'TAX_INCLUDED', calcMode: 'FIXED_RATE', status: 'PUBLISHED' }
  ],
  orders: [
    { id: 301, orderNo: 'ORD-20261201-001', customerId: 201, partnerId: 1, projectName: '华东智造 AI 算力扩容项目', grossAmount: 360000, totalAmount: 360000, receivedAmount: 240000, expectedCommission: 36000, status: 'CONFIRMED' },
    { id: 302, orderNo: 'ORD-20261204-002', customerId: 203, partnerId: 2, projectName: '南方能源信创终端采购', grossAmount: 180000, totalAmount: 180000, receivedAmount: 180000, expectedCommission: 5400, status: 'CONFIRMED' }
  ],
  receipts: [
    { id: 401, receiptNo: 'RCP-20261203-001', orderId: 301, amount: 240000, unallocatedAmount: 0, externalRef: 'BANK-20261203-8821', status: 'CONFIRMED', receivedAt: '2026-12-03 16:40:00' },
    { id: 402, receiptNo: 'RCP-20261205-002', orderId: 302, amount: 180000, unallocatedAmount: 0, externalRef: 'BANK-20261205-9102', status: 'CONFIRMED', receivedAt: '2026-12-05 11:12:00' }
  ],
  settlements: [
    { id: 501, batchNo: 'STL-202612-001', periodKey: '2026-12', totalAmount: 29400, status: 'APPROVED', createdAt: '2026-12-06 09:00:00' }
  ],
  withdrawals: [
    { id: 601, withdrawalNo: 'WDR-20261207-001', partnerId: 1, requestedAmount: 8000, amount: 8000, accountSnapshotMasked: '中国工商银行 · 6222 **** **** 4455', state: 'REQUESTED', status: 'PENDING_REVIEW', createdAt: '2026-12-07 15:20:00' },
    { id: 602, withdrawalNo: 'WDR-20261206-002', partnerId: 2, requestedAmount: 3000, amount: 3000, accountSnapshotMasked: '中国农业银行 · 6228 **** **** 6655', state: 'PAYMENT_PENDING', status: 'APPROVED', createdAt: '2026-12-06 18:10:00' }
  ],
  reconJournals: [
    {
      id: 701, journalNo: 'JRN-20261203-01', eventType: 'RECEIPT_COMMISSION', bizType: 'RECEIPT_COMMISSION', partnerId: 1, amount: 24000, reconciledFlag: 1, remark: '财务已核对', createdAt: '2026-12-03 16:41:00', netSum: '0.00',
      entries: [{ id: 1, accountBucket: 'SOURCE', signedAmount: '-24000.00' }, { id: 2, accountBucket: 'AVAILABLE', signedAmount: '24000.00' }]
    },
    {
      id: 702, journalNo: 'JRN-20261205-02', eventType: 'RECEIPT_COMMISSION', bizType: 'RECEIPT_COMMISSION', partnerId: 2, amount: 5400, reconciledFlag: 0, remark: '', createdAt: '2026-12-05 11:13:00', netSum: '0.00',
      entries: [{ id: 3, accountBucket: 'SOURCE', signedAmount: '-5400.00' }, { id: 4, accountBucket: 'AVAILABLE', signedAmount: '5400.00' }]
    },
    {
      id: 703, journalNo: 'JRN-20261205-03', eventType: 'MENTOR_SERVICE_FEE', bizType: 'MENTOR_SERVICE_FEE', partnerId: 1, amount: 2700, reconciledFlag: 0, remark: '一级培育服务费（公司池出资）', createdAt: '2026-12-05 11:13:02', netSum: '0.00',
      entries: [{ id: 5, accountBucket: 'SOURCE', signedAmount: '-2700.00' }, { id: 6, accountBucket: 'AVAILABLE', signedAmount: '2700.00' }]
    }
  ],
  audits: [
    { id: 801, actorName: '陈总（管理员）', action: 'ORDER_CONFIRM', targetType: 'SALES_ORDER', targetId: '301', reason: '确认订单并锁定佣金快照', createdAt: '2026-12-01 11:00:00' },
    { id: 802, actorName: '赵审核（财务审核）', action: 'RECEIPT_CONFIRM', targetType: 'RECEIPT', targetId: '401', reason: '银行回单核实通过', createdAt: '2026-12-03 16:40:30' }
  ]
}

function ok(config: InternalAxiosRequestConfig, data: any): AxiosResponse {
  return { data: { code: 0, message: 'ok', data }, status: 200, statusText: 'OK', headers: {}, config }
}

function fail(config: InternalAxiosRequestConfig, status: number, message: string): Promise<never> {
  return Promise.reject({ response: { status, data: { code: status, message } }, message })
}

export async function adminDemoAdapter(config: InternalAxiosRequestConfig): Promise<AxiosResponse> {
  const method = (config.method || 'get').toLowerCase()
  const path = (config.url || '').replace(/^\/api\/v1/, '')
  const body = typeof config.data === 'string' ? JSON.parse(config.data || '{}') : (config.data || {})

  if (method === 'post' && path === '/auth/login') {
    const u = USERS[body.username]
    if (!u || u.password !== body.password) {
      return fail(config, 401, '账号或密码错误（演示可用 admin / Admin@2026!）')
    }
    return ok(config, {
      token: 'demo-admin-token-' + body.username,
      user: { username: body.username, displayName: u.displayName, roles: u.roles }
    })
  }
  if (method === 'post' && path === '/auth/logout') return ok(config, null)
  if (method === 'post' && path === '/auth/password') {
    if (!body.oldPassword || !body.newPassword || String(body.newPassword).length < 8) {
      return fail(config, 400, '原密码不能为空且新密码长度不少于 8 位')
    }
    return ok(config, { updated: true })
  }

  if (method === 'get' && path === '/admin/dashboard') {
    const totalSales = state.orders.reduce((s, o) => s + o.totalAmount, 0)
    const totalReceived = state.orders.reduce((s, o) => s + o.receivedAmount, 0)
    return ok(config, {
      totalSales,
      totalReceived,
      totalReceivable: totalSales - totalReceived,
      expectedCommission: state.orders.reduce((s, o) => s + o.expectedCommission, 0),
      pendingCommission: 12000,
      availableCommission: 18700,
      frozenCommission: 8000,
      recoveryCommission: 0,
      paidCommission: 14600,
      partnerCount: state.partners.length,
      customerCount: state.customers.length,
      orderCount: state.orders.length,
      pendingClaimCount: state.claims.filter((c) => c.status === 'PENDING').length,
      pendingWithdrawalCount: state.withdrawals.filter((w) => w.status === 'PENDING_REVIEW').length,
      partnerRanking: [
        { code: 'PRT-DEMO-A', displayName: '[DEMO] 张明远', salesAmount: 360000 },
        { code: 'PRT-DEMO-B', displayName: '[DEMO] 李思齐', salesAmount: 180000 }
      ]
    })
  }

  if (method === 'get' && path === '/admin/partners') return ok(config, state.partners)
  if (method === 'post' && path === '/admin/partners') {
    const nextId = state.partners.reduce((m, x) => Math.max(m, x.id), 0) + 1
    state.partners.unshift({
      id: nextId,
      userId: nextId + 100,
      username: body.username || `partner_${nextId}`,
      code: body.code || `PRT-${nextId}`,
      displayName: body.displayName || '新伙伴',
      type: body.type || 'INDIVIDUAL',
      rankCode: body.rankCode || 'BRONZE',
      riskFrozen: Boolean(body.riskFrozen),
      referrerPartnerId: body.referrerPartnerId || null,
      status: body.status || 'ACTIVE',
      createdAt: new Date().toISOString().slice(0, 19).replace('T', ' ')
    })
    return ok(config, { created: true })
  }
  if (method === 'put' && /^\/admin\/partners\/\d+$/.test(path)) {
    const id = Number(path.split('/')[3])
    const p = state.partners.find((x) => x.id === id)
    if (!p) return fail(config, 404, '伙伴不存在')
    if (body.code) p.code = body.code
    if (body.displayName) p.displayName = body.displayName
    if (body.type) p.type = body.type
    if (body.rankCode) p.rankCode = body.rankCode
    if (typeof body.riskFrozen === 'boolean') p.riskFrozen = body.riskFrozen
    if (body.status) p.status = body.status
    if (body.referrerPartnerId !== undefined) p.referrerPartnerId = body.referrerPartnerId || null
    return ok(config, p)
  }
  if (method === 'get' && /^\/admin\/partners\/\d+\/detail$/.test(path)) {
    const id = Number(path.split('/')[3])
    const partner = state.partners.find((x) => x.id === id)
    if (!partner) return fail(config, 404, '伙伴不存在')
    const referrer = partner.referrerPartnerId ? state.partners.find((x) => x.id === partner.referrerPartnerId) || null : null
    const mentees = state.partners.filter((x) => x.referrerPartnerId === id)
    const customers = state.customers.filter((x) => x.partnerId === id)
    const claims = state.claims.filter((x) => x.partnerId === id)
    const orders = state.orders.filter((x) => x.partnerId === id)
    const withdrawals = state.withdrawals.filter((x) => x.partnerId === id)
    const journals = state.reconJournals.filter((x) => x.partnerId === id)
    const isA = id === 1
    return ok(config, {
      partner,
      username: partner.username,
      referrer,
      mentees,
      balance: isA
        ? { available: 18700, pending: 12000, frozen: 8000, paid: 14600, recovery: 0, deduction: 0 }
        : { available: 5400, pending: 0, frozen: 3000, paid: 2400, recovery: 0, deduction: 0 },
      incentive: {
        currentRank: { rankCode: partner.rankCode, rankName: partner.rankCode === 'GOLD' ? '金牌合伙人' : '银牌合伙人', maxActiveClaims: partner.rankCode === 'GOLD' ? 30 : 15 },
        activeCustomerCount: customers.length
      },
      customers,
      claims,
      orders,
      withdrawals,
      journals,
      payees: [
        { id: id * 10 + 1, holder: partner.displayName.replace('[DEMO] ', ''), bank: isA ? '中国工商银行' : '中国农业银行', accountMasked: isA ? '6222 **** **** 4455' : '6228 **** **** 6655', status: 'VERIFIED' }
      ]
    })
  }
  if (method === 'post' && /\/admin\/partners\/\d+\/status/.test(path)) {
    const id = Number(path.split('/')[3])
    const p = state.partners.find((x) => x.id === id)
    if (p) p.status = body.status
    return ok(config, p)
  }
  if (method === 'post' && /\/admin\/partners\/\d+\/referrer/.test(path)) {
    const id = Number(path.split('/')[3])
    const p = state.partners.find((x) => x.id === id)
    if (p) p.referrerPartnerId = body.referrerPartnerId
    return ok(config, p)
  }
  if (method === 'post' && path === '/admin/incentives/tier-bonus/run') {
    return ok(config, {
      awarded: [
        { partnerId: 1, bonus: 3000 },
        { partnerId: 2, bonus: 1500 }
      ],
      rewardedPartners: 2,
      totalBonus: 4500
    })
  }

  if (method === 'get' && path === '/admin/claims') return ok(config, state.claims)
  if (method === 'post' && /\/admin\/claims\/\d+\/approve/.test(path)) {
    const id = Number(path.split('/')[3])
    const c = state.claims.find((x) => x.id === id)
    if (c) c.status = 'APPROVED'
    return ok(config, c)
  }
  if (method === 'post' && /\/admin\/claims\/\d+\/reject/.test(path)) {
    const id = Number(path.split('/')[3])
    const c = state.claims.find((x) => x.id === id)
    if (c) c.status = 'REJECTED'
    return ok(config, c)
  }

  if (method === 'get' && path === '/admin/customers') return ok(config, state.customers)
  if (method === 'post' && /\/admin\/customers\/\d+\/transfer/.test(path)) return ok(config, { transferred: true })
  if (method === 'post' && /\/admin\/customers\/\d+\/promote-opp/.test(path)) {
    const id = Number(path.split('/')[3])
    const c = state.customers.find((x) => x.id === id)
    if (c) c.protectionStage = 'OPP_PROTECTED'
    return ok(config, c)
  }
  if (method === 'post' && /\/admin\/payees\/\d+\/verify/.test(path)) {
    return ok(config, { status: body.approve ? 'VERIFIED' : 'REJECTED' })
  }

  if (method === 'get' && path === '/admin/categories') return ok(config, state.categories)
  if (method === 'post' && path === '/admin/categories') {
    const nextId = state.categories.reduce((m, x) => Math.max(m, x.id), 0) + 1
    const c = { id: nextId, name: body.name || '自定义类别', sortOrder: body.sortOrder ?? nextId, status: 'ACTIVE' }
    state.categories.push(c)
    return ok(config, c)
  }
  if (method === 'put' && /^\/admin\/categories\/\d+$/.test(path)) {
    const id = Number(path.split('/')[3])
    const c = state.categories.find((x) => x.id === id)
    if (c) {
      if (body.name) c.name = body.name
      if (body.sortOrder !== undefined) c.sortOrder = body.sortOrder
      if (body.status) c.status = body.status
    }
    return ok(config, c)
  }

  if (method === 'get' && path === '/admin/incentives/ranks') return ok(config, state.ranks)
  if (method === 'post' && path === '/admin/incentives/ranks') {
    const code = String(body.rankCode || '').trim().toUpperCase()
    if (!code) return fail(config, 400, '级别编码不能为空')
    const existing = state.ranks.find((r) => r.rankCode === code)
    if (existing) {
      existing.rankName = body.rankName || existing.rankName
      existing.minReceivedSales = Number(body.minReceivedSales ?? existing.minReceivedSales)
      existing.maxActiveClaims = Number(body.maxActiveClaims ?? existing.maxActiveClaims)
      return ok(config, existing)
    }
    const created = {
      rankCode: code,
      rankName: body.rankName || code,
      minReceivedSales: Number(body.minReceivedSales ?? 0),
      maxActiveClaims: Number(body.maxActiveClaims ?? 20),
      leadProtectDays: Number(body.leadProtectDays ?? 30),
      oppProtectDays: Number(body.oppProtectDays ?? 180),
      sortOrder: state.ranks.length + 1
    }
    state.ranks.push(created)
    return ok(config, created)
  }

  if (method === 'get' && path === '/admin/products') return ok(config, state.products)
  if (method === 'post' && path === '/admin/products') {
    state.products.push({ id: Date.now(), ...body, status: 'ACTIVE' })
    return ok(config, { created: true })
  }
  if (method === 'put' && /^\/admin\/products\/\d+$/.test(path)) {
    const id = Number(path.split('/')[3])
    const prod = state.products.find((x) => x.id === id)
    if (prod) Object.assign(prod, body)
    return ok(config, prod)
  }
  if (method === 'get' && path === '/admin/rules') return ok(config, state.rules)
  if (method === 'post' && path === '/admin/rules') {
    const code = 'RULE-CUSTOM-' + (state.rules.length + 1)
    state.rules.unshift({ id: Date.now(), ruleId: code, code, ...body, status: 'DRAFT' })
    return ok(config, { created: true })
  }
  if (method === 'put' && /^\/admin\/rules\/\d+$/.test(path)) {
    const id = Number(path.split('/')[3])
    const r = state.rules.find((x) => x.id === id)
    if (r) Object.assign(r, body)
    return ok(config, r)
  }
  if (method === 'post' && /\/admin\/rules\/\d+\/publish/.test(path)) {
    const id = Number(path.split('/')[3])
    const r = state.rules.find((x) => x.id === id)
    if (r) r.status = 'PUBLISHED'
    return ok(config, r)
  }
  if (method === 'post' && /\/admin\/rules\/\d+\/retire/.test(path)) {
    const id = Number(path.split('/')[3])
    const r = state.rules.find((x) => x.id === id)
    if (r) r.status = 'RETIRED'
    return ok(config, r)
  }

  if (method === 'get' && path === '/admin/orders') return ok(config, state.orders)
  if (method === 'post' && path === '/admin/orders') {
    state.orders.unshift({ id: Date.now(), orderNo: 'ORD-DEMO-' + Date.now().toString().slice(-4), customerId: body.customerId || 201, partnerId: 1, projectName: body.projectName || '新项目订单', grossAmount: 60000, totalAmount: 60000, receivedAmount: 0, expectedCommission: 6000, status: 'DRAFT' })
    return ok(config, { created: true })
  }
  if (method === 'post' && /\/admin\/orders\/\d+\/confirm/.test(path)) {
    const id = Number(path.split('/')[3])
    const o = state.orders.find((x) => x.id === id)
    if (o) o.status = 'CONFIRMED'
    return ok(config, o)
  }

  if (method === 'get' && path === '/admin/receipts') return ok(config, state.receipts)
  if (method === 'post' && path === '/admin/receipts') {
    state.receipts.unshift({ id: Date.now(), receiptNo: 'RCP-DEMO-' + Date.now().toString().slice(-4), unallocatedAmount: 0, ...body, status: 'PENDING', receivedAt: new Date().toISOString().slice(0, 19).replace('T', ' ') })
    return ok(config, { created: true })
  }
  if (method === 'post' && /\/admin\/receipts\/\d+\/confirm/.test(path)) {
    const id = Number(path.split('/')[3])
    const r = state.receipts.find((x) => x.id === id)
    if (r) r.status = 'CONFIRMED'
    return ok(config, r)
  }

  if (method === 'get' && path === '/admin/settlements') return ok(config, state.settlements)
  if (method === 'post' && path === '/admin/settlements/preview') {
    state.settlements.unshift({ id: Date.now(), batchNo: 'STL-PREVIEW-' + Date.now().toString().slice(-4), periodKey: '2026-12-PREVIEW', totalAmount: 12000, status: 'PREVIEW', createdAt: new Date().toISOString().slice(0, 19).replace('T', ' ') })
    return ok(config, { created: true })
  }
  if (method === 'post' && /\/admin\/settlements\/\d+\/approve/.test(path)) {
    const id = Number(path.split('/')[3])
    const s = state.settlements.find((x) => x.id === id)
    if (s) s.status = 'APPROVED'
    return ok(config, s)
  }

  if (method === 'get' && path === '/admin/withdrawals') return ok(config, state.withdrawals)
  if (method === 'post' && /\/admin\/withdrawals\/\d+\/approve/.test(path)) {
    const id = Number(path.split('/')[3])
    const w = state.withdrawals.find((x) => x.id === id)
    if (w) { w.state = 'PAYMENT_PENDING'; w.status = 'APPROVED' }
    return ok(config, w)
  }
  if (method === 'post' && /\/admin\/withdrawals\/\d+\/reject/.test(path)) {
    const id = Number(path.split('/')[3])
    const w = state.withdrawals.find((x) => x.id === id)
    if (w) { w.state = 'REJECTED'; w.status = 'REJECTED' }
    return ok(config, w)
  }
  if (method === 'post' && /\/admin\/withdrawals\/\d+\/record-payment/.test(path)) {
    const id = Number(path.split('/')[3])
    const w = state.withdrawals.find((x) => x.id === id)
    if (w) { w.state = 'PAID'; w.status = 'PAID' }
    return ok(config, w)
  }

  if (method === 'get' && path === '/admin/reconciliation') {
    return ok(config, {
      healthy: true,
      checkedPartners: state.partners.length,
      unbalancedJournalCount: 0,
      balanceMismatchCount: 0,
      checkedAtUtc: new Date().toISOString()
    })
  }
  if (method === 'get' && path === '/admin/reconciliation/journals') return ok(config, state.reconJournals)
  if (method === 'post' && /\/admin\/reconciliation\/journals\/\d+\/mark/.test(path)) {
    const id = Number(path.split('/')[4])
    const j = state.reconJournals.find((x) => x.id === id)
    if (j) { j.reconciledFlag = 1; j.remark = body.remark || '财务已核对' }
    return ok(config, j)
  }
  if (method === 'get' && path === '/admin/audit-logs') return ok(config, state.audits)

  return ok(config, {})
}

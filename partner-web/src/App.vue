<template>
  <!-- Login View -->
  <div v-if="!token" class="login-page">
    <WinWinTechBg />
    <div class="glass-card login-box">
      <div class="brand-row">
        <img src="/ejet-logo.svg" alt="EJET Logo" class="logo-img" />
        <div>
          <h1>EJET 渠道合伙人</h1>
          <p>合作共赢 · 客户保障 · 佣金透明</p>
        </div>
      </div>

      <van-form @submit="doLogin">
        <van-cell-group inset class="glass-group">
          <van-field v-model="loginForm.username" name="username" label="账号" placeholder="请输入业务员账号" required />
          <van-field v-model="loginForm.password" type="password" name="password" label="密码" placeholder="请输入登录密码" required />
        </van-cell-group>
        <div style="margin-top: 18px;">
          <van-button round block type="primary" native-type="submit" :loading="loading">
            登录业务员工作台
          </van-button>
        </div>
      </van-form>
      <div class="login-note">© 2026 EJET Partner · GNU AGPL-3.0 · 版权联系 QQ: 26881858</div>
    </div>
  </div>

  <!-- Responsive PC Sidebar + H5 Bottom Nav Shell -->
  <div v-else class="portal-shell">
    <!-- PC Left Sidebar -->
    <aside class="pc-sidebar glass-card">
      <div class="side-head">
        <img src="/ejet-logo.svg" alt="EJET" class="side-logo" />
        <div>
          <div class="side-name">EJET 渠道合伙人</div>
          <div class="side-sub">{{ user?.displayName }}</div>
        </div>
      </div>
      <nav class="side-nav">
        <button
          v-for="t in navTabs"
          :key="t.key"
          :class="['side-btn', { active: activeTab === t.key }]"
          @click="switchTab(t.key)"
        >
          {{ t.label }}
        </button>
      </nav>
      <van-button size="small" round plain type="primary" block @click="doLogout">退出登录</van-button>
    </aside>

    <!-- Main Content -->
    <main class="portal-main">
      <!-- Mobile Top Header -->
      <header class="mobile-top glass-card">
        <div class="mobile-brand">
          <img src="/ejet-logo.svg" alt="EJET" class="mini-logo" />
          <div>
            <div class="mini-title">EJET 渠道合伙人</div>
            <div class="mini-sub">欢迎回来，{{ user?.displayName }}</div>
          </div>
        </div>
        <van-button size="mini" round plain type="primary" @click="hideAmount = !hideAmount">
          {{ hideAmount ? '显示金额' : '隐藏金额' }}
        </van-button>
      </header>

      <!-- 1. Home / Dashboard -->
      <section v-if="activeTab === 'home'" class="stack">
        <div class="klein-hero hero-card">
          <div class="hero-top">
            <span>当前可提现佣金（元）</span>
            <button class="eye-btn" @click="hideAmount = !hideAmount">{{ hideAmount ? '显示' : '隐藏' }}</button>
          </div>
          <div class="hero-amount money">{{ fmtMoney(dash.balance?.available, hideAmount) }}</div>
          <div class="hero-metrics">
            <div>
              <div class="hm-label">待结算</div>
              <div class="hm-val money">{{ fmtMoney(dash.balance?.pending, hideAmount) }}</div>
            </div>
            <div>
              <div class="hm-label">提现处理中</div>
              <div class="hm-val money">{{ fmtMoney(dash.balance?.frozen, hideAmount) }}</div>
            </div>
            <div>
              <div class="hm-label">累计已提现</div>
              <div class="hm-val money">{{ fmtMoney(dash.balance?.paid, hideAmount) }}</div>
            </div>
          </div>
          <div class="hero-window">
            提现开放窗口：每月 {{ dash.window?.windowStartDay || 5 }}–{{ dash.window?.windowEndDay || 10 }} 日
            （{{ dash.window?.isOpenNow ? '当前开放中' : '下次开放 ' + (dash.window?.nextWindowStart || '') }}）
          </div>
        </div>

        <div class="stat-grid">
          <div class="glass-card stat-box">
            <div class="st-label">待回款预计佣金</div>
            <div class="st-val money">{{ fmtMoney(dash.awaitingReceiptCommission, hideAmount) }}</div>
          </div>
          <div class="glass-card stat-box">
            <div class="st-label">累计销售额</div>
            <div class="st-val money">{{ fmtMoney(dash.totalSalesAmount, hideAmount) }}</div>
          </div>
          <div class="glass-card stat-box">
            <div class="st-label">我的客户</div>
            <div class="st-val money">{{ dash.customerCount ?? 0 }}</div>
          </div>
          <div class="glass-card stat-box">
            <div class="st-label">已确认订单</div>
            <div class="st-val money">{{ dash.orderCount ?? 0 }}</div>
          </div>
        </div>

        <div v-if="incentive?.currentRank" class="glass-card card-pad">
          <div class="ic-head" style="margin-bottom:8px;">
            <strong style="color:#001d6c;">合伙人职级：{{ incentive.currentRank.rankName }}</strong>
            <van-tag type="primary" round>报备额度 {{ incentive.activeCustomerCount }} / {{ incentive.currentRank.maxActiveClaims }}</van-tag>
          </div>
          <van-progress :percentage="incentive.rankProgressPercent || 0" color="#002fa7" stroke-width="8" />
          <div class="ic-meta" style="margin-top:8px;">
            累计回款 {{ fmtMoney(incentive.cumulativeReceivedSales, hideAmount) }}
            <span v-if="incentive.nextRank"> · 距离「{{ incentive.nextRank.rankName }}」目标 {{ fmtMoney(incentive.nextRank.minReceivedSales, hideAmount) }}</span>
            <span v-else> · 已达最高荣誉职级</span>
            ｜ 直接培育伙伴 {{ incentive.directMenteeCount || 0 }} 人（一级培育服务费 {{ ((incentive.mentorFeeRate || 0.015) * 100).toFixed(1) }}%）
          </div>
        </div>

        <div class="glass-card quick-box">
          <div class="section-title">快捷服务</div>
          <div class="quick-grid">
            <button class="quick-btn" @click="switchTab('customers')">客户报备</button>
            <button class="quick-btn" @click="switchTab('products')">产品中心</button>
            <button class="quick-btn" @click="switchTab('earnings')">申请提现</button>
            <button class="quick-btn" @click="exportCsv">导出对账单</button>
          </div>
        </div>
      </section>

      <!-- 2. Customers & Claims -->
      <section v-if="activeTab === 'customers'" class="stack">
        <div class="glass-card card-pad">
          <div class="section-title">提交客户报备（严密隐私保护）</div>
          <van-form @submit="submitClaim">
            <van-field v-model="claimForm.submittedName" label="单位名称" placeholder="请输入客户企业全称" required />
            <van-field v-model="claimForm.industry" label="所属行业" placeholder="如：智能制造/政企" />
            <van-field v-model="claimForm.region" label="所在省市" placeholder="如：上海市" />
            <van-field v-model="claimForm.demandNote" label="需求备注" placeholder="简述采购产品或解决方案需求" />
            <div style="margin-top: 12px;">
              <van-button round block type="primary" native-type="submit">提交客户报备</van-button>
            </div>
          </van-form>
        </div>

        <div class="glass-card card-pad">
          <div class="section-title">我的当前归属客户（{{ customers.length }}）</div>
          <van-empty v-if="!customers.length" description="暂无已生效归属客户" />
          <div v-for="c in customers" :key="c.id" class="info-card">
            <div class="ic-head">
              <strong>{{ c.legalName }}</strong>
              <van-tag type="primary" plain>{{ c.status }}</van-tag>
            </div>
            <div class="ic-meta">{{ c.customerCode }} · {{ c.industry || '通用行业' }} · {{ c.region || '—' }}</div>
          </div>
        </div>

        <div class="glass-card card-pad">
          <div class="section-title">报备进度记录</div>
          <div v-for="cl in claims" :key="cl.id" class="info-card">
            <div class="ic-head">
              <span>{{ cl.submittedName }}</span>
              <van-tag :type="cl.status === 'APPROVED' ? 'success' : cl.status === 'REJECTED' ? 'danger' : 'warning'">
                {{ cl.status }}
              </van-tag>
            </div>
            <div class="ic-meta">{{ cl.region || '' }} {{ cl.reason ? '· ' + cl.reason : '' }}</div>
          </div>
        </div>
      </section>

      <!-- 3. Orders -->
      <section v-if="activeTab === 'orders'" class="stack">
        <div class="glass-card card-pad">
          <div class="section-title">我的客户销售订单（{{ orders.length }}）</div>
          <van-empty v-if="!orders.length" description="暂无已确认订单" />
          <div v-for="o in orders" :key="o.id" class="info-card">
            <div class="ic-head">
              <strong>{{ o.projectName || o.orderNo }}</strong>
              <van-tag type="primary">{{ o.receiptStatus }}</van-tag>
            </div>
            <div class="ic-meta">单号：{{ o.orderNo }} · 客户：{{ o.customerName }}</div>
            <div class="ic-row">
              <span>成交额：<b class="money">{{ fmtMoney(o.grossAmount, hideAmount) }}</b></span>
              <span>已回款：<b class="money">{{ fmtMoney(o.receivedAmount, hideAmount) }}</b></span>
              <span class="klein-text">预计佣金：<b class="money">{{ fmtMoney(o.expectedCommission, hideAmount) }}</b></span>
            </div>
            <div style="margin-top:8px;">
              <van-button size="mini" round plain type="primary" @click="openOrderTimeline(o.id)">佣金穿透明细</van-button>
            </div>
          </div>
        </div>
        <van-popup v-model:show="timelineOpen" position="bottom" round :style="{ maxHeight: '75vh', padding: '16px' }">
          <div class="section-title">单笔订单佣金穿透（严格脱敏 · 不含内部成本）</div>
          <div v-if="timelineData?.order?.items?.length" style="margin-bottom:12px;">
            <div v-for="it in timelineData.order.items" :key="it.id" class="info-card">
              <div class="ic-head">
                <strong>行金额 {{ fmtMoney(it.grossAmount, hideAmount) }}</strong>
                <van-tag type="primary">预计佣金 {{ fmtMoney(it.expectedCommission, hideAmount) }}</van-tag>
              </div>
              <div class="ic-meta">{{ it.calcFormulaDesc || '按确认锁定费率计算' }}</div>
            </div>
          </div>
          <div class="section-title">关联不可变账本流水</div>
          <div v-for="j in (timelineData?.journals || []).slice(0, 6)" :key="j.id" class="info-card">
            <div class="ic-head"><span>{{ j.eventType }}</span><span class="ic-meta">{{ j.journalNo }}</span></div>
            <div class="ic-meta">{{ j.reason }}</div>
          </div>
        </van-popup>
      </section>

      <!-- 4. Earnings & Withdrawals -->
      <section v-if="activeTab === 'earnings'" class="stack">
        <div class="glass-card card-pad">
          <div class="section-title">申请提现（线下银行转账）</div>
          <div class="ic-meta" style="margin-bottom:10px;">
            可提现：<b class="money klein-text">{{ fmtMoney(dash.balance?.available, hideAmount) }}</b>
            ｜ 最低提现：{{ fmtMoney(dash.window?.minAmount) }}
          </div>
          <van-form @submit="submitWithdrawal">
            <van-field v-model="wdrForm.amount" type="number" label="提现金额" placeholder="请输入提现金额" required />
            <div class="payee-select">
              <span class="ps-label">收款账户</span>
              <select v-model="wdrForm.payeeId" class="native-select">
                <option v-for="p in verifiedPayees" :key="p.id" :value="p.id">
                  {{ p.bank }} / {{ p.holder }} / {{ p.accountMasked }}
                </option>
              </select>
            </div>
            <div style="margin-top: 12px;">
              <van-button round block type="primary" native-type="submit">提交提现申请</van-button>
            </div>
          </van-form>
        </div>

        <div class="glass-card card-pad">
          <div class="section-title">提现历史</div>
          <van-empty v-if="!withdrawals.length" description="暂无提现记录" />
          <div v-for="w in withdrawals" :key="w.id" class="info-card">
            <div class="ic-head">
              <strong class="money">{{ fmtMoney(w.requestedAmount, hideAmount) }}</strong>
              <van-tag :type="w.state === 'PAID' ? 'success' : w.state === 'REJECTED' ? 'danger' : 'warning'">
                {{ w.state }}
              </van-tag>
            </div>
            <div class="ic-meta">{{ w.withdrawalNo }} · {{ w.accountSnapshotMasked }}</div>
            <div v-if="w.state === 'REQUESTED'" style="margin-top:8px;">
              <van-button size="mini" plain type="danger" @click="cancelWithdrawal(w.id)">撤回申请</van-button>
            </div>
          </div>
        </div>

        <div class="glass-card card-pad">
          <div class="section-title">佣金账本流水</div>
          <div v-for="j in journals" :key="j.id" class="info-card">
            <div class="ic-head">
              <span>{{ j.eventType }}</span>
              <span class="ic-meta">{{ j.occurredAt }}</span>
            </div>
            <div class="ic-meta">{{ j.journalNo }} · {{ j.reason }}</div>
          </div>
        </div>
      </section>

      <!-- 5. Products -->
      <section v-if="activeTab === 'products'" class="stack">
        <div class="glass-card card-pad">
          <div class="section-title">产品与解决方案资料中心</div>
          <div v-for="p in products" :key="p.id" class="info-card">
            <div class="ic-head">
              <strong>{{ p.name }}</strong>
              <van-tag type="primary" plain v-if="p.applicableRate !== null">
                适用费率 {{ (Number(p.applicableRate) * 100).toFixed(1) }}%
              </van-tag>
            </div>
            <div class="ic-meta">{{ p.sku }} · {{ p.spec }}</div>
            <div class="ic-row">
              <span>参考售价：<b class="money klein-text">{{ fmtMoney(p.externalPrice) }}</b> / {{ p.unit }}</span>
              <a v-if="p.demoUrl" :href="p.demoUrl" target="_blank" rel="noopener" class="klein-link">在线演示</a>
            </div>
          </div>
        </div>
      </section>

      <!-- 6. Profile -->
      <section v-if="activeTab === 'profile'" class="stack">
        <div class="glass-card card-pad">
          <div class="section-title">个人资料与收款账户（脱敏展示）</div>
          <div class="ic-meta">登录账号：{{ user?.username }} · 姓名：{{ user?.displayName }}</div>
          <div v-for="p in payees" :key="p.id" class="info-card" style="margin-top:10px;">
            <div class="ic-head">
              <strong>{{ p.bank }}</strong>
              <van-tag :type="p.status === 'VERIFIED' ? 'success' : 'warning'">{{ p.status }}</van-tag>
            </div>
            <div class="ic-meta">户名：{{ p.holder }} · 账号：{{ p.accountMasked }}</div>
          </div>
          <div style="margin-top:16px;">
            <van-button round block plain type="danger" @click="doLogout">退出当前账号</van-button>
          </div>
        </div>
      </section>
    </main>

    <!-- Mobile Bottom Tabbar -->
    <van-tabbar v-model="mobileNav" class="mobile-tabbar" @change="onMobileNavChange">
      <van-tabbar-item name="home" icon="wap-home-o">工作台</van-tabbar-item>
      <van-tabbar-item name="customers" icon="friends-o">客户</van-tabbar-item>
      <van-tabbar-item name="orders" icon="orders-o">订单</van-tabbar-item>
      <van-tabbar-item name="earnings" icon="balance-o">收益</van-tabbar-item>
      <van-tabbar-item name="profile" icon="user-o">我的</van-tabbar-item>
    </van-tabbar>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { showSuccessToast, showFailToast } from 'vant'
import api, { fmtMoney } from './api/client'
import WinWinTechBg from './components/WinWinTechBg.vue'

const token = ref(localStorage.getItem('ejet_partner_token') || '')
const user = ref<any>(JSON.parse(localStorage.getItem('ejet_partner_user') || 'null'))
const loading = ref(false)
const hideAmount = ref(false)
const loginForm = ref({ username: '', password: '' })
const activeTab = ref('home')
const mobileNav = ref('home')

const navTabs = [
  { key: 'home', label: '工作台' },
  { key: 'customers', label: '客户与报备' },
  { key: 'orders', label: '销售订单' },
  { key: 'earnings', label: '收益与提现' },
  { key: 'products', label: '产品资料中心' },
  { key: 'profile', label: '个人中心' }
]

const dash = ref<any>({})
const incentive = ref<any>(null)
const customers = ref<any[]>([])
const claims = ref<any[]>([])
const orders = ref<any[]>([])
const withdrawals = ref<any[]>([])
const journals = ref<any[]>([])
const products = ref<any[]>([])
const payees = ref<any[]>([])
const verifiedPayees = computed(() => payees.value.filter((p) => p.status === 'VERIFIED'))

const claimForm = ref({ submittedName: '', industry: '', region: '', demandNote: '' })
const wdrForm = ref({ amount: '', payeeId: undefined as any })
const timelineOpen = ref(false)
const timelineData = ref<any>(null)

async function openOrderTimeline(orderId: number) {
  try {
    timelineData.value = (await api.get(`/partner/orders/${orderId}/timeline`) as any).data
    timelineOpen.value = true
  } catch (e: any) { showFailToast(e.message) }
}

async function doLogin() {
  loading.value = true
  try {
    const res: any = await api.post('/auth/login', loginForm.value)
    token.value = res.data.token
    user.value = res.data.user
    localStorage.setItem('ejet_partner_token', token.value)
    localStorage.setItem('ejet_partner_user', JSON.stringify(user.value))
    showSuccessToast('登录成功')
    await loadAll()
  } catch (e: any) {
    showFailToast(e.message)
  } finally {
    loading.value = false
  }
}

async function doLogout() {
  try { await api.post('/auth/logout') } catch {}
  token.value = ''
  user.value = null
  localStorage.removeItem('ejet_partner_token')
  localStorage.removeItem('ejet_partner_user')
}

function switchTab(key: string) {
  activeTab.value = key
  if (['home', 'customers', 'orders', 'earnings', 'profile'].includes(key)) {
    mobileNav.value = key
  }
  loadAll()
}

function onMobileNavChange(name: string) {
  switchTab(name)
}

async function loadAll() {
  if (!token.value) return
  try {
    dash.value = (await api.get('/partner/dashboard') as any).data
    incentive.value = (await api.get('/partner/incentives') as any).data
    if (activeTab.value === 'customers') {
      customers.value = (await api.get('/partner/customers') as any).data
      claims.value = (await api.get('/partner/claims') as any).data
    } else if (activeTab.value === 'orders') {
      orders.value = (await api.get('/partner/orders') as any).data
    } else if (activeTab.value === 'earnings') {
      withdrawals.value = (await api.get('/partner/withdrawals') as any).data
      journals.value = (await api.get('/partner/commissions') as any).data
      payees.value = (await api.get('/partner/payees') as any).data
      if (!wdrForm.value.payeeId && verifiedPayees.value.length) {
        wdrForm.value.payeeId = verifiedPayees.value[0].id
      }
    } else if (activeTab.value === 'products') {
      products.value = (await api.get('/partner/products') as any).data
    } else if (activeTab.value === 'profile') {
      payees.value = (await api.get('/partner/payees') as any).data
    }
  } catch (e: any) {
    showFailToast(e.message)
  }
}

async function submitClaim() {
  try {
    const res: any = await api.post('/partner/claims', claimForm.value)
    showSuccessToast(res.data?.notice || '报备已提交')
    claimForm.value = { submittedName: '', industry: '', region: '', demandNote: '' }
    await loadAll()
  } catch (e: any) { showFailToast(e.message) }
}

async function submitWithdrawal() {
  try {
    await api.post('/partner/withdrawals', {
      amount: Number(wdrForm.value.amount),
      payeeId: wdrForm.value.payeeId,
      idempotencyKey: 'ui-' + Date.now()
    })
    showSuccessToast('提现申请已提交并冻结余额')
    wdrForm.value.amount = ''
    await loadAll()
  } catch (e: any) { showFailToast(e.message) }
}

async function cancelWithdrawal(id: number) {
  try {
    await api.post(`/partner/withdrawals/${id}/cancel`)
    showSuccessToast('已撤回并解冻余额')
    await loadAll()
  } catch (e: any) { showFailToast(e.message) }
}

function exportCsv() {
  window.open('/api/v1/partner/commissions/export', '_blank')
}

onMounted(() => {
  if (token.value) loadAll()
})
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}
.login-box {
  position: relative;
  z-index: 2;
  width: 100%;
  max-width: 400px;
  padding: 28px 22px;
}
.brand-row {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 22px;
}
.logo-img {
  width: 54px;
  height: 54px;
  border-radius: 14px;
  box-shadow: 0 8px 20px rgba(0, 47, 167, 0.25);
}
.brand-row h1 {
  margin: 0;
  font-size: 20px;
  color: #001d6c;
}
.brand-row p {
  margin: 4px 0 0;
  font-size: 12px;
  color: #475569;
}
.glass-group {
  margin: 0 !important;
  background: rgba(255, 255, 255, 0.65) !important;
  border-radius: 14px !important;
}
.login-note {
  margin-top: 18px;
  text-align: center;
  font-size: 12px;
  color: #64748b;
}
.portal-shell {
  display: flex;
  min-height: 100vh;
  max-width: 1320px;
  margin: 0 auto;
  padding: 16px;
  gap: 18px;
}
.pc-sidebar {
  width: 228px;
  flex-shrink: 0;
  padding: 20px 14px;
  display: flex;
  flex-direction: column;
  height: calc(100vh - 32px);
  position: sticky;
  top: 16px;
}
.side-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 16px;
  border-bottom: 1px solid rgba(0, 47, 167, 0.1);
}
.side-logo { width: 38px; height: 38px; }
.side-name { font-weight: 800; color: #002fa7; font-size: 15px; }
.side-sub { font-size: 12px; color: #64748b; }
.side-nav {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 16px 0;
  flex: 1;
}
.side-btn {
  text-align: left;
  padding: 11px 14px;
  border-radius: 12px;
  border: none;
  background: transparent;
  color: #1e293b;
  font-size: 14px;
  cursor: pointer;
}
.side-btn.active {
  background: linear-gradient(135deg, #002fa7, #1d4ed8);
  color: #fff;
  box-shadow: 0 8px 18px rgba(0, 47, 167, 0.24);
}
.portal-main {
  flex: 1;
  min-width: 0;
  padding-bottom: 24px;
}
.mobile-top {
  display: none;
}
.stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.hero-card {
  padding: 22px 20px;
}
.hero-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  opacity: 0.9;
}
.eye-btn {
  background: rgba(255, 255, 255, 0.2);
  border: 1px solid rgba(255, 255, 255, 0.35);
  color: #fff;
  border-radius: 999px;
  padding: 3px 10px;
  font-size: 12px;
  cursor: pointer;
}
.hero-amount {
  font-size: 32px;
  margin: 10px 0 14px;
}
.hero-metrics {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  padding-top: 12px;
  border-top: 1px solid rgba(255, 255, 255, 0.2);
}
.hm-label { font-size: 12px; opacity: 0.85; }
.hm-val { font-size: 15px; margin-top: 2px; }
.hero-window {
  margin-top: 12px;
  font-size: 12px;
  background: rgba(255, 255, 255, 0.16);
  padding: 6px 10px;
  border-radius: 10px;
}
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}
.stat-box {
  padding: 14px;
}
.st-label { font-size: 12px; color: #64748b; }
.st-val { font-size: 18px; color: #002fa7; margin-top: 6px; }
.quick-box, .card-pad {
  padding: 16px;
}
.section-title {
  font-size: 15px;
  font-weight: 700;
  color: #001d6c;
  margin-bottom: 12px;
}
.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
}
.quick-btn {
  padding: 12px 8px;
  border-radius: 12px;
  border: 1px solid rgba(0, 47, 167, 0.16);
  background: rgba(255, 255, 255, 0.72);
  color: #002fa7;
  font-weight: 600;
  font-size: 13px;
  cursor: pointer;
}
.info-card {
  padding: 12px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.65);
  border: 1px solid rgba(0, 47, 167, 0.1);
  margin-bottom: 10px;
}
.ic-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.ic-meta {
  font-size: 12px;
  color: #64748b;
  margin-top: 4px;
  word-break: break-word;
}
.ic-row {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 8px;
  font-size: 13px;
}
.klein-text { color: #002fa7; }
.klein-link { color: #002fa7; font-weight: 600; text-decoration: none; }
.payee-select {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  border-bottom: 1px solid #ebedf0;
}
.ps-label { font-size: 14px; color: #323233; width: 76px; flex-shrink: 0; }
.native-select {
  flex: 1;
  min-width: 0;
  border: 1px solid rgba(0, 47, 167, 0.2);
  border-radius: 8px;
  padding: 6px 8px;
  background: #fff;
  font-size: 13px;
}
.mobile-tabbar { display: none; }

@media (max-width: 767px) {
  .portal-shell { padding: 10px 10px 72px; }
  .pc-sidebar { display: none; }
  .mobile-top {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 10px 14px;
    margin-bottom: 12px;
  }
  .mobile-brand { display: flex; align-items: center; gap: 10px; }
  .mini-logo { width: 32px; height: 32px; }
  .mini-title { font-weight: 800; font-size: 14px; color: #002fa7; }
  .mini-sub { font-size: 11px; color: #64748b; }
  .stat-grid { grid-template-columns: repeat(2, 1fr); }
  .quick-grid { grid-template-columns: repeat(2, 1fr); }
  .mobile-tabbar {
    display: flex;
    background: rgba(255, 255, 255, 0.88) !important;
    backdrop-filter: blur(18px);
  }
}
</style>

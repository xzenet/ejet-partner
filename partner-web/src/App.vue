<template>
  <!-- Login View -->
  <div v-if="!token" class="login-page">
    <WinWinTechBg />
    <header class="login-topbar">
      <img :src="logoDark" alt="易捷渠道管理" class="login-top-logo" />
      <span class="portal-pill">渠道合伙人工作台</span>
    </header>

    <div class="login-stage">
      <section class="login-hero">
        <h1 class="hero-headline">携手合作，共创价值</h1>
        <div class="hero-accent-bar"></div>
        <p class="hero-tagline">连接优质资源 &nbsp;·&nbsp; 共享合作机遇 &nbsp;·&nbsp; 实现持续增长</p>
      </section>

      <section class="login-card">
        <span class="card-flare card-flare-top" aria-hidden="true"></span>
        <span class="card-flare card-flare-bottom" aria-hidden="true"></span>

        <div class="card-head">
          <h2 class="card-title">欢迎登录</h2>
          <p class="card-sub">开启您的渠道合作之旅</p>
        </div>

        <form class="login-form" @submit.prevent="doLogin">
          <label class="dark-field">
            <svg class="field-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <circle cx="12" cy="8" r="4" />
              <path d="M4.5 20.5a7.5 7.5 0 0 1 15 0" />
            </svg>
            <input
              v-model="loginForm.username"
              type="text"
              autocomplete="username"
              placeholder="请输入账号"
              class="field-input"
              required
            />
          </label>

          <label class="dark-field">
            <svg class="field-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <rect x="4.5" y="10.5" width="15" height="10" rx="2.2" />
              <path d="M8 10.5V7.5a4 4 0 0 1 8 0v3" />
              <circle cx="12" cy="15.5" r="1.2" fill="currentColor" stroke="none" />
            </svg>
            <input
              v-model="loginForm.password"
              :type="showPassword ? 'text' : 'password'"
              autocomplete="current-password"
              placeholder="请输入密码"
              class="field-input"
              required
            />
            <button
              type="button"
              class="eye-toggle"
              :aria-label="showPassword ? '隐藏密码' : '显示密码'"
              @click="showPassword = !showPassword"
            >
              <svg v-if="!showPassword" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">
                <path d="M2 12s3.5-6.5 10-6.5S22 12 22 12s-3.5 6.5-10 6.5S2 12 2 12z" />
                <circle cx="12" cy="12" r="2.8" />
                <path d="M3 3l18 18" />
              </svg>
              <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">
                <path d="M2 12s3.5-6.5 10-6.5S22 12 22 12s-3.5 6.5-10 6.5S2 12 2 12z" />
                <circle cx="12" cy="12" r="2.8" />
              </svg>
            </button>
          </label>

          <div class="login-meta-row">
            <label class="remember-label">
              <input v-model="rememberAccount" type="checkbox" class="remember-check" />
              <span class="check-box"></span>
              <span>记住账号</span>
            </label>
            <button type="button" class="forgot-link" @click="onForgotPassword">忘记密码</button>
          </div>

          <button type="submit" class="login-submit-btn" :disabled="loading">
            <span class="btn-sheen" aria-hidden="true"></span>
            <span>{{ loading ? '正在登录...' : '登录系统' }}</span>
          </button>
        </form>
      </section>
    </div>

    <footer class="login-note">
      © EJET 易捷 · 渠道合作管理平台 · GNU AGPL-3.0 · 版权联系 QQ: 26881858
    </footer>
  </div>

  <!-- Responsive PC Sidebar + H5 Bottom Nav Shell -->
  <div v-else class="portal-shell">
    <!-- PC Left Sidebar -->
    <aside class="pc-sidebar glass-card">
      <div class="side-head">
        <img :src="logoLight" alt="易捷渠道管理" class="side-logo" />
        <div class="side-sub">{{ user?.displayName }}</div>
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
          <img :src="logoLight" alt="易捷渠道管理" class="mini-logo" />
          <div class="mini-sub">{{ user?.displayName }}</div>
        </div>
        <van-button size="mini" round plain type="primary" @click="hideAmount = !hideAmount">
          {{ hideAmount ? '显示金额' : '隐藏金额' }}
        </van-button>
      </header>

      <!-- 1. Home / Dashboard -->
      <section v-if="activeTab === 'home'" class="stack">
        <!-- 伙伴身份全景卡 -->
        <div class="glass-card pano-profile-card">
          <div class="pano-head">
            <div class="pano-title-row">
              <span class="pano-name">{{ dash.profile?.displayName || user?.displayName }}</span>
              <span class="pano-badge badge-id">ID: {{ dash.profile?.id ?? user?.id ?? '—' }}</span>
              <span class="pano-badge badge-rank">{{ zhLabel(dash.profile?.rankCode || incentive?.currentRank?.rankCode) || incentive?.currentRank?.rankName || '普通伙伴' }}</span>
              <span :class="['pano-badge', (dash.profile?.status || 'ACTIVE') === 'ACTIVE' ? 'badge-ok' : 'badge-warn']">
                {{ (dash.profile?.status || 'ACTIVE') === 'ACTIVE' ? '正常启用' : zhLabel(dash.profile?.status) }}
              </span>
            </div>
            <div class="pano-actions">
              <button class="outline-pill-btn" @click="hideAmount = !hideAmount">{{ hideAmount ? '显示金额' : '隐藏金额' }}</button>
              <button class="outline-pill-btn" @click="switchTab('profile')">收款账户</button>
            </div>
          </div>
          <div class="pano-meta-grid">
            <div class="pm-item"><span class="pm-k">伙伴编码：</span><b>{{ dash.profile?.code || user?.code || '—' }}</b></div>
            <div class="pm-item"><span class="pm-k">登录账号：</span><b>{{ dash.profile?.username || user?.username || '—' }}</b></div>
            <div class="pm-item"><span class="pm-k">伙伴类型：</span><b>{{ zhLabel(dash.profile?.type || 'INDIVIDUAL') }}</b></div>
            <div class="pm-item"><span class="pm-k">风控状态：</span><b :class="dash.profile?.riskFrozen ? 'text-danger' : ''">{{ dash.profile?.riskFrozen ? '风控冻结' : '正常' }}</b></div>
            <div class="pm-item"><span class="pm-k">一级引荐人：</span><b>{{ dash.profile?.referrerName || '无（直属公司）' }}</b></div>
            <div class="pm-item">
              <span class="pm-k">报备额度：</span>
              <b>{{ incentive?.activeCustomerCount ?? customers.length }} / {{ incentive?.currentRank?.maxActiveClaims ?? 30 }}</b>
            </div>
          </div>
        </div>

        <!-- 6 张资金余额全景卡（3×2） -->
        <div class="balance-six-grid">
          <div class="bal-card bal-primary">
            <div class="bal-label">可提现余额</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.available, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">待结算佣金</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.pending, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">提现冻结中</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.frozen, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">累计已发放</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.paid, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">退款待抵扣</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.recovery ?? 0, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">累计扣减</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.deduction ?? 0, hideAmount) }}</div>
          </div>
        </div>

        <!-- 经营概览与提现窗口条 -->
        <div class="glass-card window-strip">
          <div class="ws-item">
            <span class="ws-k">提现开放窗口</span>
            <b class="klein-text">每月 {{ dash.window?.windowStartDay || 5 }}–{{ dash.window?.windowEndDay || 10 }} 日</b>
            <span class="ws-pill" :class="dash.window?.isOpenNow ? 'pill-open' : 'pill-wait'">
              {{ dash.window?.isOpenNow ? '当前开放中' : '下次开放 ' + (dash.window?.nextWindowStart || '') }}
            </span>
          </div>
          <div class="ws-stats">
            <span>待回款预计佣金：<b class="money klein-text">{{ fmtMoney(dash.awaitingReceiptCommission, hideAmount) }}</b></span>
            <span>累计销售额：<b class="money">{{ fmtMoney(dash.totalSalesAmount, hideAmount) }}</b></span>
          </div>
        </div>

        <!-- 全景业务明细 5 标签页 -->
        <div class="glass-card card-pad">
          <div class="pano-tabs">
            <button :class="['ptab-btn', { active: homePanoTab === 'customers' }]" @click="homePanoTab = 'customers'">
              名下客户 ({{ customers.length }})
            </button>
            <button :class="['ptab-btn', { active: homePanoTab === 'orders' }]" @click="homePanoTab = 'orders'">
              关联订单 ({{ orders.length }})
            </button>
            <button :class="['ptab-btn', { active: homePanoTab === 'ledger' }]" @click="homePanoTab = 'ledger'">
              提现与佣金流水 ({{ withdrawals.length + journals.length }})
            </button>
            <button :class="['ptab-btn', { active: homePanoTab === 'claims' }]" @click="homePanoTab = 'claims'">
              客户报备 ({{ claims.length }})
            </button>
            <button :class="['ptab-btn', { active: homePanoTab === 'team' }]" @click="homePanoTab = 'team'">
              培育伙伴与收款账户
            </button>
          </div>

          <!-- Tab 1: 名下客户 -->
          <div v-if="homePanoTab === 'customers'" class="pano-tab-body">
            <van-empty v-if="!customers.length" description="暂无名下归属客户" />
            <div v-else class="table-wrap">
              <table class="pano-table">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>客户编码</th>
                    <th>客户名称</th>
                    <th>行业</th>
                    <th>地区</th>
                    <th>状态/保护期</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="c in customers" :key="c.id">
                    <td>{{ c.id }}</td>
                    <td class="mono">{{ c.customerCode }}</td>
                    <td><b>{{ c.legalName }}</b></td>
                    <td>{{ c.industry || '通用行业' }}</td>
                    <td>{{ c.region || '—' }}</td>
                    <td><span class="stage-pill">{{ zhLabel(c.protectionStage || c.status) }}</span></td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>

          <!-- Tab 2: 关联订单 -->
          <div v-if="homePanoTab === 'orders'" class="pano-tab-body">
            <van-empty v-if="!orders.length" description="暂无关联销售订单" />
            <div v-else class="table-wrap">
              <table class="pano-table">
                <thead>
                  <tr>
                    <th>订单号</th>
                    <th>项目 / 客户</th>
                    <th>合同额</th>
                    <th>已回款</th>
                    <th>预计佣金</th>
                    <th>状态</th>
                    <th>明细</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="o in orders" :key="o.id">
                    <td class="mono">{{ o.orderNo }}</td>
                    <td>
                      <b>{{ o.projectName || '—' }}</b>
                      <div class="sub-line">{{ o.customerName }}</div>
                    </td>
                    <td class="money">{{ fmtMoney(o.grossAmount ?? o.totalAmount, hideAmount) }}</td>
                    <td class="money">{{ fmtMoney(o.receivedAmount, hideAmount) }}</td>
                    <td class="money klein-text"><b>{{ fmtMoney(o.expectedCommission, hideAmount) }}</b></td>
                    <td><span class="stage-pill">{{ zhLabel(o.receiptStatus || o.status) }}</span></td>
                    <td><button class="mini-link-btn" @click="openOrderTimeline(o.id)">穿透</button></td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>

          <!-- Tab 3: 提现与佣金流水 -->
          <div v-if="homePanoTab === 'ledger'" class="pano-tab-body">
            <div v-if="withdrawals.length" style="margin-bottom:12px;">
              <div class="sub-head">提现申请记录（{{ withdrawals.length }}）</div>
              <div v-for="w in withdrawals" :key="'hw-' + w.id" class="info-card">
                <div class="ic-head">
                  <strong class="money">{{ fmtMoney(w.requestedAmount ?? w.amount, hideAmount) }}</strong>
                  <van-tag :type="(w.state || w.status) === 'PAID' ? 'success' : (w.state || w.status) === 'REJECTED' ? 'danger' : 'warning'">
                    {{ zhLabel(w.state || w.status) }}
                  </van-tag>
                </div>
                <div class="ic-meta">{{ w.withdrawalNo }} · {{ w.accountSnapshotMasked || w.createdAt }}</div>
              </div>
            </div>
            <div class="sub-head">佣金账本流水（{{ journals.length }}）</div>
            <van-empty v-if="!journals.length" description="暂无佣金流水" />
            <div v-for="j in journals" :key="'hj-' + j.id" class="info-card">
              <div class="ic-head">
                <strong>{{ zhLabel(j.eventType || j.bizType) }}</strong>
                <span v-if="j.amount !== undefined && j.amount !== null" :class="['money', Number(j.amount) >= 0 ? 'amt-pos' : 'amt-neg']">
                  {{ Number(j.amount) >= 0 ? '+' : '' }}{{ fmtMoney(j.amount, hideAmount) }}
                </span>
              </div>
              <div class="ic-meta">{{ j.journalNo }} · {{ j.occurredAt || j.createdAt }}</div>
              <div class="ic-meta">{{ j.reason || j.remark }}</div>
            </div>
          </div>

          <!-- Tab 4: 客户报备 -->
          <div v-if="homePanoTab === 'claims'" class="pano-tab-body">
            <van-empty v-if="!claims.length" description="暂无客户报备记录" />
            <div v-for="cl in claims" :key="'hc-' + cl.id" class="info-card">
              <div class="ic-head">
                <strong>{{ cl.submittedName }}</strong>
                <van-tag :type="cl.status === 'APPROVED' ? 'success' : cl.status === 'REJECTED' ? 'danger' : 'warning'">
                  {{ zhLabel(cl.status) }}
                </van-tag>
              </div>
              <div class="ic-meta" v-if="cl.projectName">
                项目：<b>{{ cl.projectName }}</b>
                <span v-if="cl.productCategory"> · {{ cl.productCategory }}</span>
                <span v-if="cl.budgetAmount"> · 预算 <b class="klein-text">{{ fmtMoney(cl.budgetAmount, hideAmount) }}</b></span>
              </div>
              <div class="ic-meta">
                <span v-if="cl.contactName">联系人：{{ cl.contactName }}{{ cl.contactTitle ? '（' + cl.contactTitle + '）' : '' }} · </span>
                {{ cl.industry || '通用行业' }} · {{ cl.region || '—' }}
              </div>
            </div>
          </div>

          <!-- Tab 5: 培育伙伴与收款账户 -->
          <div v-if="homePanoTab === 'team'" class="pano-tab-body">
            <div class="sub-head">直接培育伙伴（{{ (dash.mentees || []).length }} 人 · 一级培育服务费 {{ ((incentive?.mentorFeeRate || 0.015) * 100).toFixed(1) }}%）</div>
            <van-empty v-if="!(dash.mentees || []).length" description="暂无直接培育伙伴" />
            <div v-else class="table-wrap" style="margin-bottom:14px;">
              <table class="pano-table">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>伙伴编码</th>
                    <th>伙伴名称</th>
                    <th>类型</th>
                    <th>职级</th>
                    <th>状态</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="m in dash.mentees" :key="m.id">
                    <td>{{ m.id }}</td>
                    <td class="mono">{{ m.code }}</td>
                    <td><b>{{ m.displayName }}</b></td>
                    <td>{{ zhLabel(m.type) }}</td>
                    <td><span class="stage-pill">{{ zhLabel(m.rankCode) }}</span></td>
                    <td>{{ zhLabel(m.status) }}</td>
                  </tr>
                </tbody>
              </table>
            </div>

            <div class="sub-head">已绑定收款银行账户（{{ payees.length }}）</div>
            <van-empty v-if="!payees.length" description="尚未绑定收款银行账户" />
            <div v-for="p in payees" :key="'hp-' + p.id" class="info-card">
              <div class="ic-head">
                <strong>{{ p.bank || p.bankName }}</strong>
                <van-tag :type="p.status === 'VERIFIED' ? 'success' : 'warning'">{{ zhLabel(p.status) }}</van-tag>
              </div>
              <div class="ic-meta">户名：{{ p.holder || p.accountName }} · 账号：{{ p.accountMasked || p.accountNoMasked }}</div>
            </div>
          </div>
        </div>

        <!-- 合伙人职级进度 -->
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

        <!-- 快捷服务 -->
        <div class="glass-card quick-box">
          <div class="section-title">快捷服务</div>
          <div class="quick-grid">
            <button class="quick-btn" @click="switchTab('customers')">客户报备</button>
            <button class="quick-btn" @click="switchTab('products')">产品中心</button>
            <button class="quick-btn" @click="switchTab('earnings')">申请提现</button>
            <button class="quick-btn" @click="exportCsv">导出对账单</button>
          </div>
        </div>

        <!-- 消息通知 -->
        <div v-if="notifications.length" class="glass-card card-pad">
          <div class="section-title">消息通知（{{ notifications.filter((n: any) => !n.readFlag).length }} 条未读）</div>
          <div v-for="n in notifications" :key="n.id" class="info-card">
            <div class="ic-head">
              <strong>{{ n.title }}</strong>
              <van-button v-if="!n.readFlag" size="mini" plain type="primary" @click="markNotifRead(n)">标为已读</van-button>
              <van-tag v-else type="default" plain>已读</van-tag>
            </div>
            <div class="ic-meta">{{ n.content }}</div>
            <div class="ic-meta">{{ n.createdAt }}</div>
          </div>
        </div>
      </section>

      <!-- 2. Customers & Claims -->
      <section v-if="activeTab === 'customers'" class="stack">
        <div class="glass-card card-pad">
          <div class="section-title">提交客户报备（严密隐私保护 · 手机号与单位名称加密防撞单）</div>
          <van-form @submit="submitClaim">
            <van-field v-model="claimForm.submittedName" label="单位名称" placeholder="请输入客户企业/单位全称" required />
            <van-field v-model="claimForm.identityCode" label="信用代码" placeholder="统一社会信用代码（选填，用于精准查重）" />
            <van-field v-model="claimForm.projectName" label="项目名称" placeholder="如：智慧园区二期服务器扩容项目" required />
            <div class="payee-select">
              <span class="ps-label">产品类别</span>
              <select v-model="claimForm.productCategory" class="native-select">
                <option value="电脑硬件">电脑硬件</option>
                <option value="服务器">服务器</option>
                <option value="软件">软件</option>
                <option value="系统集成">系统集成</option>
                <option value="广告">广告</option>
                <option value="其他定制方案">其他定制方案</option>
              </select>
            </div>
            <van-field v-model="claimForm.budgetAmount" type="number" label="预算金额(元)" placeholder="预计项目采购预算，如 500000" />
            <van-field v-model="claimForm.expectedSignDate" label="预计签约" placeholder="如：2027-03" />
            <van-field v-model="claimForm.contactName" label="联系人" placeholder="请输入报备单位对接人姓名" required />
            <van-field v-model="claimForm.contactTitle" label="联系人职务" placeholder="如：信息中心主任 / 采购经理" />
            <van-field v-model="claimForm.contactPhone" type="tel" label="联系电话" placeholder="请输入联系人手机号或座机（加密存储）" required />
            <van-field v-model="claimForm.industry" label="所属行业" placeholder="如：智能制造 / 政企 / 教育 / 医疗" />
            <van-field v-model="claimForm.region" label="所在省市" placeholder="如：上海市" />
            <van-field v-model="claimForm.demandNote" type="textarea" rows="2" autosize label="需求备注" placeholder="简述采购产品清单、竞争情况或需要公司支持的事项" />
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
              <van-tag type="primary" plain>{{ zhLabel(c.protectionStage || c.status) }}</van-tag>
            </div>
            <div class="ic-meta">{{ c.customerCode }} · {{ c.industry || '通用行业' }} · {{ c.region || '—' }}</div>
            <div v-if="(c.protectionStage || c.status) !== 'DEAL_BOUND'" style="margin-top:8px;">
              <van-button size="mini" round plain type="primary" @click="renewProtection(c.id)">申请续期保护</van-button>
            </div>
          </div>
        </div>

        <div class="glass-card card-pad">
          <div class="section-title">报备进度记录</div>
          <div v-for="cl in claims" :key="cl.id" class="info-card">
            <div class="ic-head">
              <strong>{{ cl.submittedName }}</strong>
              <van-tag :type="cl.status === 'APPROVED' ? 'success' : cl.status === 'REJECTED' ? 'danger' : 'warning'">
                {{ zhLabel(cl.status) }}
              </van-tag>
            </div>
            <div class="ic-meta" v-if="cl.projectName">
              项目：<b>{{ cl.projectName }}</b>
              <span v-if="cl.productCategory"> · {{ cl.productCategory }}</span>
              <span v-if="cl.budgetAmount"> · 预算 <b class="klein-text">{{ fmtMoney(cl.budgetAmount, hideAmount) }}</b></span>
              <span v-if="cl.expectedSignDate"> · 预计签约 {{ cl.expectedSignDate }}</span>
            </div>
            <div class="ic-meta">
              <span v-if="cl.contactName">联系人：{{ cl.contactName }}{{ cl.contactTitle ? '（' + cl.contactTitle + '）' : '' }} · </span>
              {{ cl.industry || '通用行业' }} · {{ cl.region || '—' }}
              <span v-if="cl.reason"> · 审批意见：{{ cl.reason }}</span>
            </div>
            <div class="ic-meta" v-if="cl.demandNote">需求备注：{{ cl.demandNote }}</div>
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
              <van-tag type="primary">{{ zhLabel(o.receiptStatus || o.status) }}</van-tag>
            </div>
            <div class="ic-meta">单号：{{ o.orderNo }} · 客户：{{ o.customerName }}</div>
            <div class="ic-row">
              <span>成交额：<b class="money">{{ fmtMoney(o.grossAmount ?? o.totalAmount, hideAmount) }}</b></span>
              <span>已回款：<b class="money">{{ fmtMoney(o.receivedAmount, hideAmount) }}</b></span>
              <span class="klein-text">预计佣金：<b class="money">{{ fmtMoney(o.expectedCommission, hideAmount) }}</b></span>
            </div>
            <div style="margin-top:8px;">
              <van-button size="mini" round plain type="primary" @click="openOrderTimeline(o.id)">佣金穿透明细</van-button>
            </div>
          </div>
        </div>
      </section>

      <!-- 4. Earnings & Withdrawals -->
      <section v-if="activeTab === 'earnings'" class="stack">
        <!-- 6 张资金余额全景卡（收益总览） -->
        <div class="balance-six-grid">
          <div class="bal-card bal-primary">
            <div class="bal-label">可提现余额</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.available, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">待结算佣金</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.pending, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">提现冻结中</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.frozen, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">累计已发放</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.paid, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">退款待抵扣</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.recovery ?? 0, hideAmount) }}</div>
          </div>
          <div class="bal-card">
            <div class="bal-label">累计扣减</div>
            <div class="bal-val money">{{ fmtMoney(dash.balance?.deduction ?? 0, hideAmount) }}</div>
          </div>
        </div>

        <!-- 收益窗口与导出对账单条 -->
        <div class="glass-card window-strip">
          <div class="ws-item">
            <span class="ws-k">提现开放窗口</span>
            <b class="klein-text">每月 {{ dash.window?.windowStartDay || 5 }}–{{ dash.window?.windowEndDay || 10 }} 日</b>
            <span class="ws-pill" :class="dash.window?.isOpenNow ? 'pill-open' : 'pill-wait'">
              {{ dash.window?.isOpenNow ? '当前开放中' : '下次开放 ' + (dash.window?.nextWindowStart || '') }}
            </span>
          </div>
          <div class="ws-stats">
            <span>待回款预计佣金：<b class="money klein-text">{{ fmtMoney(dash.awaitingReceiptCommission, hideAmount) }}</b></span>
            <button class="outline-pill-btn" @click="hideAmount = !hideAmount">{{ hideAmount ? '显示金额' : '隐藏金额' }}</button>
            <button class="outline-pill-btn" @click="exportCsv">导出对账单</button>
          </div>
        </div>

        <div class="glass-card card-pad">
          <div class="section-title">申请提现（线下银行转账）</div>
          <div class="ic-meta" style="margin-bottom:10px;">
            当前可提现：<b class="money klein-text">{{ fmtMoney(dash.balance?.available, hideAmount) }}</b>
            ｜ 最低提现门槛：{{ fmtMoney(dash.window?.minAmount ?? 100) }}
          </div>
          <van-form @submit="submitWithdrawal">
            <van-field v-model="wdrForm.amount" type="number" label="提现金额" placeholder="请输入提现金额" required />
            <div class="payee-select">
              <span class="ps-label">收款账户</span>
              <select v-model="wdrForm.payeeId" class="native-select">
                <option v-for="p in verifiedPayees" :key="p.id" :value="p.id">
                  {{ p.bank || p.bankName }} / {{ p.holder || p.accountName }} / {{ p.accountMasked || p.accountNoMasked }}
                </option>
              </select>
            </div>
            <div style="margin-top: 12px;">
              <van-button round block type="primary" native-type="submit">提交提现申请</van-button>
            </div>
          </van-form>
        </div>

        <!-- 收益与流水全景标签页 -->
        <div class="glass-card card-pad">
          <div class="pano-tabs">
            <button :class="['ptab-btn', { active: earnPanoTab === 'journals' }]" @click="earnPanoTab = 'journals'">
              佣金账本流水 ({{ journals.length }})
            </button>
            <button :class="['ptab-btn', { active: earnPanoTab === 'withdrawals' }]" @click="earnPanoTab = 'withdrawals'">
              提现记录 ({{ withdrawals.length }})
            </button>
            <button :class="['ptab-btn', { active: earnPanoTab === 'orders' }]" @click="earnPanoTab = 'orders'">
              关联订单收益 ({{ orders.length }})
            </button>
          </div>

          <div v-if="earnPanoTab === 'journals'" class="pano-tab-body">
            <van-empty v-if="!journals.length" description="暂无佣金账本流水" />
            <div v-for="j in journals" :key="j.id" class="info-card">
              <div class="ic-head">
                <strong>{{ zhLabel(j.eventType || j.bizType) }}</strong>
                <span v-if="j.amount !== undefined && j.amount !== null" :class="['money', Number(j.amount) >= 0 ? 'amt-pos' : 'amt-neg']">
                  {{ Number(j.amount) >= 0 ? '+' : '' }}{{ fmtMoney(j.amount, hideAmount) }}
                </span>
              </div>
              <div class="ic-meta">{{ j.journalNo }} · {{ j.occurredAt || j.createdAt }}</div>
              <div class="ic-meta">{{ j.reason || j.remark }}</div>
            </div>
          </div>

          <div v-if="earnPanoTab === 'withdrawals'" class="pano-tab-body">
            <van-empty v-if="!withdrawals.length" description="暂无提现记录" />
            <div v-for="w in withdrawals" :key="w.id" class="info-card">
              <div class="ic-head">
                <strong class="money">{{ fmtMoney(w.requestedAmount ?? w.amount, hideAmount) }}</strong>
                <van-tag
                  :type="(w.state || w.status) === 'PAID' ? 'success' : (w.state || w.status) === 'REJECTED' ? 'danger' : 'warning'"
                >
                  {{ zhLabel(w.state || w.status) }}
                </van-tag>
              </div>
              <div class="ic-meta">{{ w.withdrawalNo }} · {{ w.accountSnapshotMasked || w.createdAt }}</div>
              <div v-if="(w.state || w.status) === 'REQUESTED' || (w.state || w.status) === 'PENDING_REVIEW'" style="margin-top:8px;">
                <van-button size="mini" plain type="danger" @click="cancelWithdrawal(w.id)">撤回申请</van-button>
              </div>
            </div>
          </div>

          <div v-if="earnPanoTab === 'orders'" class="pano-tab-body">
            <van-empty v-if="!orders.length" description="暂无关联订单收益" />
            <div v-else class="table-wrap">
              <table class="pano-table">
                <thead>
                  <tr>
                    <th>订单号</th>
                    <th>项目 / 客户</th>
                    <th>合同额</th>
                    <th>已回款</th>
                    <th>预计佣金</th>
                    <th>状态</th>
                    <th>明细</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="o in orders" :key="'eo-' + o.id">
                    <td class="mono">{{ o.orderNo }}</td>
                    <td>
                      <b>{{ o.projectName || '—' }}</b>
                      <div class="sub-line">{{ o.customerName }}</div>
                    </td>
                    <td class="money">{{ fmtMoney(o.grossAmount ?? o.totalAmount, hideAmount) }}</td>
                    <td class="money">{{ fmtMoney(o.receivedAmount, hideAmount) }}</td>
                    <td class="money klein-text"><b>{{ fmtMoney(o.expectedCommission, hideAmount) }}</b></td>
                    <td><span class="stage-pill">{{ zhLabel(o.receiptStatus || o.status) }}</span></td>
                    <td><button class="mini-link-btn" @click="openOrderTimeline(o.id)">穿透</button></td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </section>

      <!-- 5. Products -->
      <section v-if="activeTab === 'products'" class="stack">
        <div class="glass-card card-pad">
          <div class="section-title">产品与解决方案资料中心</div>
          <van-field v-model="productKeyword" placeholder="搜索产品名称、编码或标签..." clearable style="margin-bottom:10px;border-radius:10px;" />
          <van-empty v-if="!filteredProducts.length" description="未找到匹配的产品" />
          <div v-for="p in filteredProducts" :key="p.id" class="info-card">
            <div class="ic-head">
              <strong>{{ p.name }}</strong>
              <van-tag type="primary" plain v-if="p.applicableRate !== null && p.applicableRate !== undefined">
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
              <strong>{{ p.bank || p.bankName }}</strong>
              <van-tag :type="p.status === 'VERIFIED' ? 'success' : 'warning'">{{ zhLabel(p.status) }}</van-tag>
            </div>
            <div class="ic-meta">户名：{{ p.holder || p.accountName }} · 账号：{{ p.accountMasked || p.accountNoMasked }}</div>
          </div>
        </div>

        <div class="glass-card card-pad">
          <div class="section-title">新增收款银行账户（提交后由财务核验）</div>
          <van-form @submit="addPayee">
            <van-field v-model="payeeForm.holder" label="开户户名" placeholder="请输入收款人姓名或公司全称" required />
            <van-field v-model="payeeForm.bank" label="开户银行" placeholder="如：中国工商银行上海分行" required />
            <van-field v-model="payeeForm.account" label="银行卡号" placeholder="请输入完整收款卡号（AES 加密存储）" required />
            <div style="margin-top: 12px;">
              <van-button round block type="primary" native-type="submit">提交收款账户</van-button>
            </div>
          </van-form>
          <div style="margin-top:12px;">
            <van-button round block plain type="primary" @click="switchTab('help')">观看教学演示视频与帮助手册</van-button>
          </div>
        </div>

        <div class="glass-card card-pad">
          <div class="section-title">修改登录密码</div>
          <van-form @submit="changePassword">
            <van-field v-model="pwdForm.oldPassword" type="password" label="当前密码" placeholder="请输入当前密码" required />
            <van-field v-model="pwdForm.newPassword" type="password" label="新密码" placeholder="至少 8 位安全密码" required />
            <van-field v-model="pwdForm.confirmPassword" type="password" label="确认新密码" placeholder="请再次输入新密码" required />
            <div style="margin-top: 12px;">
              <van-button round block type="primary" native-type="submit">确认修改密码</van-button>
            </div>
          </van-form>
          <div style="margin-top:16px;">
            <van-button round block plain type="danger" @click="doLogout">退出当前账号</van-button>
          </div>
        </div>
      </section>

      <!-- 7. Tutorial Video & Help Center -->
      <section v-if="activeTab === 'help'" class="stack">
        <PartnerHelpCenter />
      </section>

      <!-- Shared Order Commission Timeline Popup -->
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
        <div v-for="j in (timelineData?.journals || timelineData?.events || []).slice(0, 6)" :key="j.id || j.time" class="info-card">
          <div class="ic-head">
            <span>{{ j.title || zhLabel(j.eventType || j.bizType) }}</span>
            <span class="ic-meta">{{ j.journalNo || j.time }}</span>
          </div>
          <div class="ic-meta">{{ j.reason || j.detail }}</div>
        </div>
      </van-popup>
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
import { showToast, showSuccessToast, showFailToast } from 'vant'
import api, { fmtMoney } from './api/client'
import WinWinTechBg from './components/WinWinTechBg.vue'
import PartnerHelpCenter from './components/PartnerHelpCenter.vue'
import { zhLabel, zhTip } from './utils/zhLabels'

const logoDark = `${import.meta.env.BASE_URL}ejet-logo-dark.png`
const logoLight = `${import.meta.env.BASE_URL}ejet-logo.png`

const token = ref(localStorage.getItem('ejet_partner_token') || '')
const user = ref<any>(JSON.parse(localStorage.getItem('ejet_partner_user') || 'null'))
const loading = ref(false)
const hideAmount = ref(false)
const savedPartnerUser = localStorage.getItem('ejet_partner_saved_username') || ''
const loginForm = ref({ username: savedPartnerUser, password: '' })
const rememberAccount = ref(true)
const showPassword = ref(false)
const activeTab = ref('home')
const homePanoTab = ref<'customers' | 'orders' | 'ledger' | 'claims' | 'team'>('customers')
const earnPanoTab = ref<'journals' | 'withdrawals' | 'orders'>('journals')

const pwdForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })
async function changePassword() {
  if (!pwdForm.value.oldPassword || !pwdForm.value.newPassword) {
    showFailToast('请输入当前密码与新密码')
    return
  }
  if (pwdForm.value.newPassword.length < 8) {
    showFailToast('新密码长度至少 8 位')
    return
  }
  if (pwdForm.value.newPassword !== pwdForm.value.confirmPassword) {
    showFailToast('两次输入的新密码不一致')
    return
  }
  try {
    await api.post('/auth/password', {
      oldPassword: pwdForm.value.oldPassword,
      newPassword: pwdForm.value.newPassword
    })
    showSuccessToast('密码修改成功')
    pwdForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  } catch (e: any) {
    showFailToast(e.message || '修改密码失败')
  }
}

function onForgotPassword() {
  showToast('请联系渠道运营管理员重置密码（技术支持 QQ: 26881858）')
}
const mobileNav = ref('home')

const navTabs = [
  { key: 'home', label: '工作台' },
  { key: 'customers', label: '客户与报备' },
  { key: 'orders', label: '销售订单' },
  { key: 'earnings', label: '收益与提现' },
  { key: 'products', label: '产品资料中心' },
  { key: 'profile', label: '个人中心' },
  { key: 'help', label: '教学与帮助' }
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
const notifications = ref<any[]>([])
const productKeyword = ref('')
const filteredProducts = computed(() => {
  const kw = productKeyword.value.trim().toLowerCase()
  if (!kw) return products.value
  return products.value.filter((p: any) =>
    `${p.name || ''} ${p.sku || ''} ${p.spec || ''} ${p.tags || ''}`.toLowerCase().includes(kw)
  )
})
const payeeForm = ref({ holder: '', bank: '', account: '' })
const verifiedPayees = computed(() => payees.value.filter((p) => p.status === 'VERIFIED'))

const claimForm = ref({
  submittedName: '',
  identityCode: '',
  projectName: '',
  productCategory: '系统集成',
  budgetAmount: '',
  expectedSignDate: '',
  contactName: '',
  contactTitle: '',
  contactPhone: '',
  industry: '',
  region: '',
  demandNote: ''
})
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
    if (rememberAccount.value) {
      localStorage.setItem('ejet_partner_saved_username', loginForm.value.username)
    } else {
      localStorage.removeItem('ejet_partner_saved_username')
    }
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
    try { notifications.value = (await api.get('/partner/notifications') as any).data || [] } catch {}
    if (activeTab.value === 'home') {
      const [cRes, clRes, oRes, wRes, jRes, pRes] = await Promise.allSettled([
        api.get('/partner/customers'),
        api.get('/partner/claims'),
        api.get('/partner/orders'),
        api.get('/partner/withdrawals'),
        api.get('/partner/commissions'),
        api.get('/partner/payees')
      ])
      if (cRes.status === 'fulfilled') customers.value = (cRes.value as any).data || []
      if (clRes.status === 'fulfilled') claims.value = (clRes.value as any).data || []
      if (oRes.status === 'fulfilled') orders.value = (oRes.value as any).data || []
      if (wRes.status === 'fulfilled') withdrawals.value = (wRes.value as any).data || []
      if (jRes.status === 'fulfilled') journals.value = (jRes.value as any).data || []
      if (pRes.status === 'fulfilled') payees.value = (pRes.value as any).data || []
    } else if (activeTab.value === 'customers') {
      customers.value = (await api.get('/partner/customers') as any).data
      claims.value = (await api.get('/partner/claims') as any).data
    } else if (activeTab.value === 'orders') {
      orders.value = (await api.get('/partner/orders') as any).data
    } else if (activeTab.value === 'earnings') {
      const [wRes, jRes, pRes, oRes] = await Promise.allSettled([
        api.get('/partner/withdrawals'),
        api.get('/partner/commissions'),
        api.get('/partner/payees'),
        api.get('/partner/orders')
      ])
      if (wRes.status === 'fulfilled') withdrawals.value = (wRes.value as any).data || []
      if (jRes.status === 'fulfilled') journals.value = (jRes.value as any).data || []
      if (pRes.status === 'fulfilled') payees.value = (pRes.value as any).data || []
      if (oRes.status === 'fulfilled') orders.value = (oRes.value as any).data || []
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

async function markNotifRead(n: any) {
  try {
    await api.post(`/partner/notifications/${n.id}/read`)
    n.readFlag = 1
  } catch (e: any) { showFailToast(e.message) }
}

async function renewProtection(customerId: number) {
  try {
    await api.post(`/partner/customers/${customerId}/renew-protection`, { extendDays: 30, reason: '伙伴持续跟进申请延长保护期' })
    showSuccessToast('保护期已申请延长 30 天')
    await loadAll()
  } catch (e: any) { showFailToast(e.message) }
}

async function addPayee() {
  try {
    await api.post('/partner/payees', payeeForm.value)
    showSuccessToast('收款银行账户已提交，等待财务实名核验')
    payeeForm.value = { holder: '', bank: '', account: '' }
    await loadAll()
  } catch (e: any) { showFailToast(e.message) }
}

async function submitClaim() {
  try {
    const payload = {
      ...claimForm.value,
      budgetAmount: claimForm.value.budgetAmount ? Number(claimForm.value.budgetAmount) : null
    }
    const res: any = await api.post('/partner/claims', payload)
    showSuccessToast(res.data?.notice || '报备已提交')
    claimForm.value = {
      submittedName: '',
      identityCode: '',
      projectName: '',
      productCategory: '系统集成',
      budgetAmount: '',
      expectedSignDate: '',
      contactName: '',
      contactTitle: '',
      contactPhone: '',
      industry: '',
      region: '',
      demandNote: ''
    }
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

async function exportCsv() {
  if (import.meta.env.VITE_DEMO_MODE === 'true') {
    const list = journals.value.length ? journals.value : ((await api.get('/partner/commissions') as any).data || [])
    const rows = [
      ['账本流水号', '业务类型', '金额(元)', '时间', '备注'],
      ...list.map((j: any) => [
        j.journalNo || '',
        zhLabel(j.eventType || j.bizType),
        String(j.amount ?? ''),
        j.occurredAt || j.createdAt || '',
        j.reason || j.remark || ''
      ])
    ]
    const csv = '\uFEFF' + rows.map((r) => r.map((c) => `"${String(c).replace(/"/g, '""')}"`).join(',')).join('\n')
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = `ejet_commission_statement_${new Date().toISOString().slice(0, 10)}.csv`
    a.click()
    URL.revokeObjectURL(a.href)
    showSuccessToast('对账单 CSV 已生成下载')
    return
  }
  window.open('/api/v1/partner/commissions/export', '_blank')
}

onMounted(() => {
  if (token.value) loadAll()
})
</script>

<style scoped>
.login-page {
  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 28px clamp(20px, 5vw, 72px) 22px;
  overflow: hidden;
  color: #f8fafc;
}
.login-topbar {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 14px;
  animation: fadeSlideDown 0.65s cubic-bezier(0.22, 1, 0.36, 1) both;
}
.login-top-logo {
  height: 46px;
  width: auto;
  object-fit: contain;
  filter: drop-shadow(0 6px 18px rgba(14, 165, 233, 0.25));
}
.portal-pill {
  padding: 4px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: #a7f3d0;
  background: rgba(8, 207, 142, 0.16);
  border: 1px solid rgba(52, 211, 153, 0.38);
  backdrop-filter: blur(8px);
}
.login-stage {
  position: relative;
  z-index: 2;
  width: 100%;
  max-width: 1240px;
  margin: auto;
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(320px, 440px);
  align-items: center;
  gap: clamp(28px, 6vw, 88px);
  padding: 24px 0 36px;
}
.login-hero {
  align-self: start;
  padding-top: clamp(16px, 5vh, 52px);
  animation: fadeSlideUp 0.8s cubic-bezier(0.22, 1, 0.36, 1) 0.08s both;
}
.hero-headline {
  margin: 0;
  font-size: clamp(32px, 4.4vw, 56px);
  font-weight: 800;
  letter-spacing: 0.04em;
  line-height: 1.18;
  color: #ffffff;
  text-shadow: 0 8px 32px rgba(2, 12, 42, 0.55);
}
.hero-accent-bar {
  position: relative;
  width: 108px;
  height: 5px;
  margin: 22px 0 24px;
  border-radius: 999px;
  background: linear-gradient(90deg, #1668ff 0%, #09cf8f 100%);
  box-shadow: 0 0 18px rgba(9, 207, 143, 0.55);
  overflow: hidden;
}
.hero-accent-bar::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.85), transparent);
  transform: translateX(-100%);
  animation: barGlide 3.2s ease-in-out infinite;
}
.hero-tagline {
  margin: 0;
  font-size: clamp(14px, 1.45vw, 20px);
  font-weight: 400;
  letter-spacing: 0.06em;
  color: rgba(219, 234, 254, 0.86);
}
.login-card {
  position: relative;
  z-index: 2;
  width: 100%;
  padding: 42px 36px 40px;
  border-radius: 22px;
  background: linear-gradient(155deg, rgba(24, 54, 122, 0.48) 0%, rgba(11, 28, 72, 0.58) 100%);
  border: 1px solid rgba(147, 197, 253, 0.32);
  box-shadow:
    0 24px 64px rgba(1, 8, 28, 0.6),
    inset 0 1px 0 rgba(255, 255, 255, 0.22),
    inset 0 -1px 0 rgba(56, 189, 248, 0.18);
  backdrop-filter: blur(22px) saturate(135%);
  -webkit-backdrop-filter: blur(22px) saturate(135%);
  animation: cardEnter 0.85s cubic-bezier(0.22, 1, 0.36, 1) 0.14s both;
  overflow: hidden;
}
.card-flare {
  position: absolute;
  left: 15%;
  width: 70%;
  height: 2px;
  pointer-events: none;
  background: linear-gradient(90deg, transparent, rgba(125, 211, 252, 0.95), rgba(255, 255, 255, 0.98), rgba(52, 211, 153, 0.85), transparent);
  filter: drop-shadow(0 0 10px rgba(56, 189, 248, 0.9));
}
.card-flare-top {
  top: 0;
  animation: flareSweep 5.5s ease-in-out infinite alternate;
}
.card-flare-bottom {
  bottom: 0;
  opacity: 0.72;
  animation: flareSweep 5.5s ease-in-out infinite alternate-reverse;
}
.card-head {
  margin-bottom: 28px;
}
.card-title {
  margin: 0;
  font-size: 32px;
  font-weight: 700;
  letter-spacing: 0.03em;
  color: #ffffff;
}
.card-sub {
  margin: 8px 0 0;
  font-size: 14px;
  color: rgba(191, 219, 254, 0.78);
}
.login-form {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.dark-field {
  display: flex;
  align-items: center;
  gap: 12px;
  height: 52px;
  padding: 0 16px;
  border-radius: 12px;
  background: rgba(10, 24, 62, 0.46);
  border: 1px solid rgba(148, 197, 255, 0.32);
  transition: border-color 0.25s ease, box-shadow 0.25s ease, background-color 0.25s ease;
}
.dark-field:focus-within {
  background: rgba(12, 30, 76, 0.68);
  border-color: rgba(56, 189, 248, 0.9);
  box-shadow: 0 0 0 3px rgba(56, 189, 248, 0.2), 0 0 22px rgba(22, 104, 255, 0.25);
}
.field-icon {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  color: rgba(191, 219, 254, 0.8);
}
.field-input {
  flex: 1;
  min-width: 0;
  height: 100%;
  border: none;
  outline: none;
  background: transparent;
  color: #ffffff;
  font-size: 15px;
  letter-spacing: 0.01em;
}
.field-input::placeholder {
  color: rgba(191, 219, 254, 0.56);
}
.eye-toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  background: transparent;
  color: rgba(191, 219, 254, 0.68);
  cursor: pointer;
  transition: color 0.2s;
}
.eye-toggle:hover {
  color: #ffffff;
}
.eye-toggle svg {
  width: 20px;
  height: 20px;
}
.login-meta-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 2px;
  font-size: 14px;
}
.remember-label {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  color: rgba(219, 234, 254, 0.88);
  cursor: pointer;
  user-select: none;
}
.remember-check {
  position: absolute;
  opacity: 0;
  width: 0;
  height: 0;
}
.check-box {
  width: 18px;
  height: 18px;
  border-radius: 5px;
  border: 1px solid rgba(147, 197, 253, 0.5);
  background: rgba(10, 24, 62, 0.55);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s ease;
}
.remember-check:checked + .check-box {
  border-color: #2563eb;
  background: linear-gradient(135deg, #1668ff, #2563eb);
  box-shadow: 0 0 12px rgba(37, 99, 235, 0.55);
}
.remember-check:checked + .check-box::after {
  content: '';
  width: 5px;
  height: 9px;
  border-right: 2px solid #ffffff;
  border-bottom: 2px solid #ffffff;
  transform: rotate(42deg) translate(-1px, -1px);
}
.forgot-link {
  border: none;
  background: transparent;
  padding: 0;
  font-size: 14px;
  color: #60a5fa;
  cursor: pointer;
  transition: color 0.2s;
}
.forgot-link:hover {
  color: #34d399;
}
.login-submit-btn {
  position: relative;
  overflow: hidden;
  width: 100%;
  height: 52px;
  margin-top: 10px;
  border: none;
  border-radius: 12px;
  background: linear-gradient(90deg, #1565ff 0%, #1198e8 52%, #08cf8e 100%);
  color: #ffffff;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.08em;
  cursor: pointer;
  box-shadow: 0 10px 28px rgba(17, 152, 232, 0.38), 0 0 22px rgba(8, 207, 142, 0.24);
  transition: transform 0.2s ease, box-shadow 0.25s ease, filter 0.25s ease;
}
.login-submit-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  filter: brightness(1.06);
  box-shadow: 0 14px 34px rgba(17, 152, 232, 0.5), 0 0 28px rgba(8, 207, 142, 0.38);
}
.login-submit-btn:active:not(:disabled) {
  transform: translateY(1px);
}
.login-submit-btn:disabled {
  opacity: 0.72;
  cursor: wait;
}
.btn-sheen {
  position: absolute;
  top: 0;
  left: -60%;
  width: 45%;
  height: 100%;
  background: linear-gradient(110deg, transparent, rgba(255, 255, 255, 0.36), transparent);
  transform: skewX(-20deg);
  animation: btnSheen 3.6s ease-in-out infinite;
}
.login-note {
  position: relative;
  z-index: 2;
  text-align: center;
  font-size: 13px;
  letter-spacing: 0.04em;
  color: rgba(191, 219, 254, 0.68);
}
@keyframes fadeSlideDown {
  from { opacity: 0; transform: translateY(-14px); }
  to { opacity: 1; transform: translateY(0); }
}
@keyframes fadeSlideUp {
  from { opacity: 0; transform: translateY(20px); }
  to { opacity: 1; transform: translateY(0); }
}
@keyframes cardEnter {
  from { opacity: 0; transform: translateY(24px) scale(0.98); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}
@keyframes barGlide {
  0%, 20% { transform: translateX(-110%); }
  65%, 100% { transform: translateX(130%); }
}
@keyframes flareSweep {
  0% { transform: translateX(-14%); opacity: 0.65; }
  50% { opacity: 1; }
  100% { transform: translateX(14%); opacity: 0.65; }
}
@keyframes btnSheen {
  0%, 35% { left: -60%; }
  75%, 100% { left: 130%; }
}
@media (max-width: 920px) {
  .login-stage {
    grid-template-columns: 1fr;
    gap: 28px;
    padding: 16px 0 24px;
  }
  .login-hero {
    padding-top: 8px;
  }
  .login-card {
    max-width: 440px;
    margin: 0 auto;
    padding: 34px 26px 32px;
  }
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
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding-bottom: 14px;
  border-bottom: 1px solid rgba(0, 47, 167, 0.1);
}
.side-logo {
  height: 38px;
  max-width: 100%;
  width: auto;
  object-fit: contain;
}
.side-sub { font-size: 12px; color: #64748b; }
.side-nav {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 16px 0;
  flex: 1;
}
.side-btn {
  position: relative;
  text-align: left;
  padding: 11px 14px;
  border-radius: 12px;
  border: none;
  background: transparent;
  color: #1e293b;
  font-size: 14px;
  cursor: pointer;
  transition: background-color 0.2s, color 0.2s;
}
.side-btn:hover {
  background: rgba(0, 47, 167, 0.08);
  color: #002fa7;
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

/* Panoramic Partner Profile Card */
.pano-profile-card {
  padding: 20px 22px;
  background: linear-gradient(135deg, rgba(240, 246, 255, 0.92), rgba(255, 255, 255, 0.92));
  border: 1px solid rgba(0, 47, 167, 0.14);
}
.pano-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.pano-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.pano-name {
  font-size: 20px;
  font-weight: 800;
  color: #001d6c;
  letter-spacing: 0.01em;
}
.pano-badge {
  display: inline-flex;
  align-items: center;
  padding: 2px 9px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 600;
}
.badge-id {
  background: rgba(0, 47, 167, 0.08);
  color: #002fa7;
  border: 1px solid rgba(0, 47, 167, 0.16);
}
.badge-rank {
  background: rgba(37, 99, 235, 0.1);
  color: #1d4ed8;
}
.badge-ok {
  background: rgba(16, 185, 129, 0.12);
  color: #059669;
}
.badge-warn {
  background: rgba(245, 158, 11, 0.14);
  color: #d97706;
}
.pano-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.outline-pill-btn {
  padding: 5px 14px;
  border-radius: 999px;
  border: 1px solid rgba(0, 47, 167, 0.35);
  background: rgba(255, 255, 255, 0.85);
  color: #002fa7;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s;
}
.outline-pill-btn:hover {
  background: #002fa7;
  color: #fff;
}
.pano-meta-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 24px;
  font-size: 13px;
  color: #1e293b;
}
.pm-item {
  display: flex;
  align-items: baseline;
  gap: 4px;
}
.pm-k {
  color: #64748b;
  flex-shrink: 0;
}
.text-danger { color: #dc2626; }

/* 6-Card Commission Balance Grid */
.balance-six-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.bal-card {
  padding: 16px 18px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.88);
  border: 1px solid rgba(0, 47, 167, 0.12);
  box-shadow: 0 4px 16px rgba(15, 23, 42, 0.04);
  transition: transform 0.2s, box-shadow 0.2s;
}
.bal-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 22px rgba(0, 47, 167, 0.08);
}
.bal-card.bal-primary {
  background: linear-gradient(135deg, #002fa7 0%, #1d4ed8 100%);
  border-color: transparent;
  color: #ffffff;
  box-shadow: 0 10px 24px rgba(0, 47, 167, 0.24);
}
.bal-label {
  font-size: 12px;
  color: #64748b;
  margin-bottom: 8px;
}
.bal-primary .bal-label {
  color: rgba(219, 234, 254, 0.92);
}
.bal-val {
  font-size: 22px;
  font-weight: 800;
  color: #0f172a;
  letter-spacing: -0.01em;
}
.bal-primary .bal-val {
  color: #ffffff;
}

/* Window & Summary Strip */
.window-strip {
  padding: 12px 18px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 13px;
}
.ws-item, .ws-stats {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.ws-k { color: #64748b; }
.ws-pill {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}
.pill-open {
  background: rgba(16, 185, 129, 0.14);
  color: #059669;
}
.pill-wait {
  background: rgba(245, 158, 11, 0.14);
  color: #d97706;
}

/* Panoramic Detail Tabs & Tables */
.pano-tabs {
  display: flex;
  gap: 4px;
  border-bottom: 1px solid rgba(0, 47, 167, 0.12);
  margin-bottom: 14px;
  overflow-x: auto;
  scrollbar-width: none;
}
.pano-tabs::-webkit-scrollbar { display: none; }
.ptab-btn {
  padding: 9px 14px;
  border: none;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: #475569;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition: color 0.2s, border-color 0.2s;
}
.ptab-btn:hover { color: #002fa7; }
.ptab-btn.active {
  color: #002fa7;
  border-bottom-color: #002fa7;
}
.pano-tab-body { min-height: 90px; }
.table-wrap { overflow-x: auto; }
.pano-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
.pano-table th {
  text-align: left;
  padding: 10px 10px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  background: rgba(241, 245, 249, 0.72);
  border-bottom: 1px solid rgba(0, 47, 167, 0.08);
  white-space: nowrap;
}
.pano-table td {
  padding: 11px 10px;
  color: #1e293b;
  border-bottom: 1px solid rgba(15, 23, 42, 0.06);
  vertical-align: middle;
}
.pano-table tbody tr:hover {
  background: rgba(0, 47, 167, 0.025);
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  color: #475569;
}
.sub-line {
  font-size: 11px;
  color: #64748b;
  margin-top: 2px;
}
.stage-pill {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 600;
  color: #002fa7;
  background: rgba(0, 47, 167, 0.06);
  border: 1px solid rgba(0, 47, 167, 0.25);
  white-space: nowrap;
}
.mini-link-btn {
  padding: 3px 10px;
  border-radius: 6px;
  border: 1px solid rgba(0, 47, 167, 0.3);
  background: #fff;
  color: #002fa7;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.mini-link-btn:hover {
  background: #002fa7;
  color: #fff;
}
.sub-head {
  font-size: 13px;
  font-weight: 700;
  color: #334155;
  margin-bottom: 8px;
}
.amt-pos {
  color: #059669;
  font-weight: 700;
}
.amt-neg {
  color: #dc2626;
  font-weight: 700;
}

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
  .mini-logo { height: 30px; width: auto; object-fit: contain; }
  .mini-title { font-weight: 800; font-size: 14px; color: #002fa7; }
  .mini-sub { font-size: 11px; color: #64748b; }
  .pano-meta-grid { grid-template-columns: 1fr; }
  .balance-six-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .bal-val { font-size: 18px; }
  .stat-grid { grid-template-columns: repeat(2, 1fr); }
  .quick-grid { grid-template-columns: repeat(2, 1fr); }
  .mobile-tabbar {
    display: flex;
    background: rgba(255, 255, 255, 0.88) !important;
    backdrop-filter: blur(18px);
  }
}
</style>

<template>
  <!-- Login Screen -->
  <div v-if="!token" class="login-wrap">
    <WinWinTechBg />
    <header class="login-topbar">
      <img :src="logoDark" alt="易捷渠道管理" class="login-top-logo" />
      <span class="portal-pill">公司管理中心</span>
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

    <footer class="login-foot">
      © EJET 易捷 · 渠道合作管理平台 · GNU AGPL-3.0 · 版权联系 QQ: 26881858
    </footer>
  </div>

  <!-- Main Workspace -->
  <div v-else class="admin-shell">
    <aside class="sidebar glass-panel">
      <div class="side-brand">
        <img :src="logoLight" alt="易捷渠道管理" class="side-logo" />
      </div>
      <nav class="nav-list">
        <button
          v-for="item in navItems"
          :key="item.key"
          :class="['nav-item', { active: activeTab === item.key }]"
          @click="switchTab(item.key)"
        >
          <span>{{ item.label }}</span>
        </button>
      </nav>
      <div class="side-user">
        <div class="user-name">{{ user?.displayName }}</div>
        <div class="user-role">{{ zhRoles(user?.roles) }}</div>
        <el-button size="small" plain @click="doLogout" style="width:100%;margin-top:8px;">退出登录</el-button>
      </div>
    </aside>

    <main class="main-area">
      <header class="top-bar glass-panel">
        <div>
          <h2 class="page-title">{{ currentTitle }}</h2>
          <span class="page-hint">
            标准时区记账 · 北京时间业务日历 · 复式不可变佣金账本
          </span>
        </div>
        <div class="top-actions" style="display:flex;gap:8px;flex-wrap:wrap;">
          <el-button
            v-if="['partners', 'orders', 'withdrawals', 'reconciliation'].includes(activeTab)"
            size="small"
            plain
            type="success"
            @click="exportCurrentCsv"
          >导出 CSV</el-button>
          <el-button size="small" plain @click="switchTab('help')">教学与帮助</el-button>
          <el-button size="small" plain @click="openPwdDialog">修改密码</el-button>
          <el-button type="primary" plain size="small" @click="refreshCurrent">刷新数据</el-button>
        </div>
      </header>

      <!-- 1. Dashboard -->
      <section v-if="activeTab === 'dashboard'" class="section-grid">
        <div class="kpi-grid">
          <div class="klein-gradient-card kpi-card">
            <div class="kpi-head-row">
              <span class="kpi-label">确认销售总额</span>
              <span class="kpi-badge-light">本月 +18.6%</span>
            </div>
            <div class="kpi-value money">{{ fmtMoney(dash.totalSales) }}</div>
            <div class="kpi-sub">实收 {{ fmtMoney(dash.totalReceived) }} · 应收 {{ fmtMoney(dash.totalReceivable) }}</div>
          </div>
          <div class="glass-panel kpi-card">
            <div class="kpi-head-row">
              <span class="kpi-label">预计总佣金</span>
              <span class="kpi-badge-blue">快照锁定</span>
            </div>
            <div class="kpi-value money text-klein">{{ fmtMoney(dash.expectedCommission) }}</div>
            <div class="kpi-sub">待结算 {{ fmtMoney(dash.pendingCommission) }}</div>
          </div>
          <div class="glass-panel kpi-card">
            <div class="kpi-head-row">
              <span class="kpi-label">可提现 / 冻结中</span>
              <span class="kpi-badge-green">复式实时</span>
            </div>
            <div class="kpi-value money text-klein">{{ fmtMoney(dash.availableCommission) }}</div>
            <div class="kpi-sub">冻结 {{ fmtMoney(dash.frozenCommission) }} · 待抵扣 {{ fmtMoney(dash.recoveryCommission) }}</div>
          </div>
          <div class="glass-panel kpi-card">
            <div class="kpi-head-row">
              <span class="kpi-label">累计已支付佣金</span>
              <span class="kpi-badge-blue">审付分离</span>
            </div>
            <div class="kpi-value money text-klein">{{ fmtMoney(dash.paidCommission) }}</div>
            <div class="kpi-sub">伙伴 {{ dash.partnerCount || 0 }} · 客户 {{ dash.customerCount || 0 }} · 订单 {{ dash.orderCount || 0 }}</div>
          </div>
        </div>

        <!-- Executive Dynamic Charts -->
        <AdminDashboardCharts :dash="dash" />

        <div class="two-col">
          <div class="glass-panel panel-box">
            <h3 class="box-title">渠道销售业绩排名</h3>
            <el-table :data="dash.partnerRanking || []" size="small">
              <el-table-column prop="code" label="伙伴编码" width="140" />
              <el-table-column prop="displayName" label="业务员" />
              <el-table-column label="累计销售额" align="right">
                <template #default="{ row }"><span class="money">{{ fmtMoney(row.salesAmount) }}</span></template>
              </el-table-column>
            </el-table>
          </div>
          <div class="glass-panel panel-box">
            <h3 class="box-title">待办事项队列</h3>
            <div class="todo-list">
              <div class="todo-item" @click="switchTab('claims')">
                <span>待审核客户报备</span>
                <el-tag type="primary" effect="dark" round>{{ dash.pendingClaimCount || 0 }}</el-tag>
              </div>
              <div class="todo-item" @click="switchTab('withdrawals')">
                <span>待审批提现申请</span>
                <el-tag type="warning" effect="dark" round>{{ dash.pendingWithdrawalCount || 0 }}</el-tag>
              </div>
              <div class="todo-item" @click="switchTab('reconciliation')">
                <span>每日复式账本核对</span>
                <el-tag type="success" round>立即核验</el-tag>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- 2. Partners -->
      <section v-if="activeTab === 'partners'" class="glass-panel panel-box">
        <div class="box-head">
          <h3 class="box-title">渠道业务员管理（点击伙伴姓名或「详情」查看名下客户与全部关联账务）</h3>
          <div style="display:flex;gap:8px;">
            <el-button type="success" plain size="small" @click="runTierBonus">发放月度阶梯冲刺奖</el-button>
            <el-button type="primary" size="small" @click="openCreatePartner">新建渠道伙伴</el-button>
          </div>
        </div>
        <el-table :data="partners" size="small">
          <el-table-column prop="id" label="ID" width="72" />
          <el-table-column prop="code" label="编码" width="130" />
          <el-table-column label="姓名/主体" min-width="150">
            <template #default="{ row }">
              <button class="partner-link-btn" @click="openPartnerDetail(row.id)">
                {{ row.displayName }}
              </button>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="82">
            <template #default="{ row }">
              <el-tag size="small" effect="plain" type="info">{{ row.type === 'ENTERPRISE' ? '企业' : '个人' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="rankCode" label="职级" width="120">
            <template #default="{ row }">
              <el-tag type="primary" effect="light" size="small">
                {{ zhLabel(row.rankCode || 'BRONZE') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="referrerPartnerId" label="引荐人ID" width="90">
            <template #default="{ row }">{{ row.referrerPartnerId || '—' }}</template>
          </el-table-column>
          <el-table-column label="风控" width="84">
            <template #default="{ row }">
              <el-tag
                :type="row.riskFrozen ? 'warning' : 'success'"
                effect="plain"
                size="small"
              >
                {{ row.riskFrozen ? '已冻结' : '正常' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="96">
            <template #default="{ row }">
              <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'danger'" size="small">
                {{ zhLabel(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="320" fixed="right">
            <template #default="{ row }">
              <el-button size="small" type="primary" link @click="openPartnerDetail(row.id)">详情</el-button>
              <el-button size="small" type="primary" plain @click="openEditPartner(row)">编辑</el-button>
              <el-button size="small" plain @click="bindReferrerPrompt(row)">引荐人</el-button>
              <el-button
                size="small"
                :type="row.status === 'ACTIVE' ? 'danger' : 'success'"
                plain

                @click="togglePartner(row)"
              >
                {{ row.status === 'ACTIVE' ? '停用' : '启用' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>

      <!-- 3. Claims & Customers -->
      <section v-if="activeTab === 'claims'" class="section-grid">
        <div class="glass-panel panel-box">
          <h3 class="box-title">客户报备审批箱（HMAC 防重）</h3>
          <el-table :data="claims" size="small">
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column label="报备伙伴ID" width="100">
              <template #default="{ row }">{{ row.applicantPartnerId ?? row.partnerId ?? '—' }}</template>
            </el-table-column>
            <el-table-column prop="submittedName" label="客户单位名称" min-width="180" />
            <el-table-column label="项目名称 / 类别" min-width="190">
              <template #default="{ row }">
                <div style="font-weight:600;color:#0f172a;">{{ row.projectName || '—' }}</div>
                <div style="font-size:12px;color:#64748b;">
                  {{ row.productCategory || '未分类' }} · {{ row.region || '—' }}
                  <span v-if="row.expectedSignDate"> · 预计 {{ row.expectedSignDate }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="联系人" width="135">
              <template #default="{ row }">
                <div>{{ row.contactName || '—' }}</div>
                <div v-if="row.contactTitle" style="font-size:12px;color:#64748b;">{{ row.contactTitle }}</div>
              </template>
            </el-table-column>
            <el-table-column label="预算金额" align="right" width="120">
              <template #default="{ row }">
                <span v-if="row.budgetAmount" class="money text-klein">{{ fmtMoney(row.budgetAmount) }}</span>
                <span v-else>—</span>
              </template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="120">
              <template #default="{ row }">
                <el-tag
                  :type="row.status === 'APPROVED' ? 'success' : row.status === 'CONFLICT' ? 'warning' : 'info'"
                  size="small"
                >
                  {{ zhLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="170">
              <template #default="{ row }">
                <template v-if="row.status === 'SUBMITTED' || row.status === 'CONFLICT' || row.status === 'PENDING'">
                  <el-button size="small" type="primary" @click="approveClaim(row.id)">批准</el-button>
                  <el-button size="small" type="danger" plain @click="rejectClaim(row.id)">驳回</el-button>
                </template>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="glass-panel panel-box">
          <h3 class="box-title">正式客户与当前归属</h3>
          <el-table :data="customers" size="small">
            <el-table-column prop="customerCode" label="客户编号" width="150" />
            <el-table-column prop="legalName" label="客户名称" min-width="180" />
            <el-table-column prop="industry" label="行业" width="100" />
            <el-table-column prop="partnerId" label="归属伙伴ID" width="100" />
            <el-table-column label="保护阶段" width="120">
              <template #default="{ row }">
                <el-tag size="small" type="primary" effect="plain">
                  {{ zhLabel(row.protectionStage || row.status || 'ACTIVE') }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="215">
              <template #default="{ row }">
                <el-button
                  v-if="row.protectionStage === 'LEAD_PROTECTED'"
                  size="small"
                  type="primary"
                  link
                  @click="promoteCustomerOpp(row)"
                >
                  转商机保护
                </el-button>
                <el-button size="small" plain @click="transferCustomerPrompt(row)">归属转移</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <!-- 4. Products & Rules -->
      <section v-if="activeTab === 'products'" class="section-grid">
        <div class="two-col">
          <!-- Custom Product Categories -->
          <div class="glass-panel panel-box">
            <div class="box-head">
              <h3 class="box-title">产品类别管理（支持自定义添加）</h3>
              <el-button type="primary" plain size="small" @click="openCategoryDialog()">+ 自定义类别</el-button>
            </div>
            <div style="display:flex;flex-wrap:wrap;gap:8px;">
              <el-tag
                v-for="cat in categories"
                :key="cat.id"
                size="large"
                effect="light"
                type="primary"
                style="cursor:pointer;"

                @click="openCategoryDialog(cat)"
              >
                {{ cat.name }}
              </el-tag>
            </div>
            <p class="hint-line">内置「电脑硬件、服务器、软件、系统集成、广告」，点击任意标签可修改，或点击右上角自由扩充。</p>
          </div>

          <!-- Custom Partner Rank Thresholds -->
          <div class="glass-panel panel-box">
            <div class="box-head">
              <h3 class="box-title">渠道伙伴级别与晋升门槛（可自定义）</h3>
              <el-button type="primary" plain size="small" @click="openRankDialog()">+ 自定义级别</el-button>
            </div>
            <el-table :data="ranks" size="small">
              <el-table-column prop="rankName" label="级别名称" width="110" />
              <el-table-column label="累计回款门槛" align="right">
                <template #default="{ row }">
                  <span class="money">{{ Number(row.minReceivedSales) > 0 ? fmtMoney(row.minReceivedSales) + ' 以上' : '默认（0元起）' }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="maxActiveClaims" label="报备额度" width="85" align="center" />
              <el-table-column label="操作" width="76">
                <template #default="{ row }">
                  <el-button size="small" type="primary" link @click="openRankDialog(row)">编辑</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </div>

        <!-- Custom 8-Level Commission Rules -->
        <div class="glass-panel panel-box">
          <div class="box-head">
            <h3 class="box-title">自定义佣金规则引擎（8 级优先级 · 支持按伙伴级别 / 产品类别 / 级别+产品自由组合）</h3>
            <el-button type="primary" size="small" @click="openRuleDialog()">+ 自定义佣金规则</el-button>
          </div>
          <el-table :data="rules" size="small">
            <el-table-column label="规则编码" width="145">
              <template #default="{ row }">{{ row.ruleId || row.code }}</template>
            </el-table-column>
            <el-table-column label="适用维度" width="148">
              <template #default="{ row }">
                <el-tag size="small" effect="plain" type="primary">{{ zhLabel(row.scope) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="匹配条件（级别 / 伙伴 / 类别 / 产品）" min-width="210">
              <template #default="{ row }">{{ formatRuleTarget(row) }}</template>
            </el-table-column>
            <el-table-column label="计提模式" width="135">
              <template #default="{ row }">
                <span>{{ zhLabel(row.calcMode || 'FIXED_RATE') }}</span>
              </template>
            </el-table-column>
            <el-table-column label="费率" width="90" align="right">
              <template #default="{ row }"><b class="text-klein">{{ (Number(row.rate) * 100).toFixed(2) }}%</b></template>
            </el-table-column>
            <el-table-column label="计佣口径" width="105">
              <template #default="{ row }">
                <span>{{ zhLabel(row.basisType) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="105">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'PUBLISHED' ? 'success' : row.status === 'RETIRED' ? 'info' : 'warning'">
                  {{ zhLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="185" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" link @click="openRuleDialog(row)">编辑</el-button>
                <el-button v-if="row.status !== 'PUBLISHED'" size="small" type="success" plain @click="publishRule(row.id)">发布</el-button>
                <el-button v-if="row.status === 'PUBLISHED'" size="small" type="danger" link @click="retireRule(row.id)">停用</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <!-- Products Catalog -->
        <div class="glass-panel panel-box">
          <div class="box-head">
            <h3 class="box-title">产品与解决方案目录（成本独立授权）</h3>
            <el-button type="primary" size="small" @click="openProductDialog()">新增产品</el-button>
          </div>
          <el-table :data="products" size="small">
            <el-table-column prop="sku" label="产品编码" width="135" />
            <el-table-column prop="name" label="产品名称" min-width="200" />
            <el-table-column label="产品类别" width="115">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">{{ categoryName(row.categoryId) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="对外售价" align="right" width="125">
              <template #default="{ row }"><span class="money">{{ fmtMoney(row.externalPrice) }}</span></template>
            </el-table-column>
            <el-table-column label="内部成本" align="right" width="125">
              <template #default="{ row }">
                <span class="money" v-if="row.internalCost !== undefined">{{ fmtMoney(row.internalCost) }}</span>
                <span v-else>—</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="95">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
                  {{ zhLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90">
              <template #default="{ row }">
                <el-button size="small" type="primary" link @click="openProductDialog(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <!-- 5. Orders & Receipts -->
      <section v-if="activeTab === 'orders'" class="section-grid">
        <div class="glass-panel panel-box">
          <div class="box-head">
            <h3 class="box-title">销售合同与订单（确认即锁快照）</h3>
            <el-button type="primary" size="small" @click="orderDialog = true">新建草稿订单</el-button>
          </div>
          <el-table :data="orders" size="small">
            <el-table-column prop="orderNo" label="订单编号" width="190" />
            <el-table-column prop="projectName" label="项目名称" />
            <el-table-column label="订单金额" align="right" width="120">
              <template #default="{ row }"><span class="money">{{ fmtMoney(row.grossAmount ?? row.totalAmount) }}</span></template>
            </el-table-column>
            <el-table-column label="已回款" align="right" width="120">
              <template #default="{ row }"><span class="money">{{ fmtMoney(row.receivedAmount) }}</span></template>
            </el-table-column>
            <el-table-column label="预计佣金" align="right" width="120">
              <template #default="{ row }"><span class="money text-klein">{{ fmtMoney(row.expectedCommission) }}</span></template>
            </el-table-column>
            <el-table-column label="状态" width="105">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'CONFIRMED' ? 'success' : 'info'">
                  {{ zhLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="180">
              <template #default="{ row }">
                <el-button v-if="row.status === 'DRAFT'" size="small" type="primary" @click="confirmOrder(row.id)">确认锁快照</el-button>
                <el-button v-else size="small" plain @click="openReceiptDialog(row.id)">录入回款</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="glass-panel panel-box">
          <h3 class="box-title">回款单与财务确认</h3>
          <el-table :data="receipts" size="small">
            <el-table-column label="回款编号" width="190">
              <template #default="{ row }">{{ row.receiptNo || ('回款单 #' + row.id) }}</template>
            </el-table-column>
            <el-table-column prop="orderId" label="订单ID" width="80" />
            <el-table-column label="回款额" align="right" width="120">
              <template #default="{ row }"><span class="money">{{ fmtMoney(row.amount) }}</span></template>
            </el-table-column>
            <el-table-column label="未分配预收" align="right" width="120">
              <template #default="{ row }"><span class="money">{{ fmtMoney(row.unallocatedAmount ?? 0) }}</span></template>
            </el-table-column>
            <el-table-column prop="externalRef" label="外部凭证号" />
            <el-table-column label="状态" width="105">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'CONFIRMED' ? 'success' : 'warning'">
                  {{ zhLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="130">
              <template #default="{ row }">
                <el-button v-if="row.status === 'DRAFT' || row.status === 'PENDING'" size="small" type="success" @click="confirmReceipt(row.id)">财务确认</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <!-- 6. Settlements & Withdrawals -->
      <section v-if="activeTab === 'withdrawals'" class="section-grid">
        <div class="glass-panel panel-box">
          <div class="box-head">
            <h3 class="box-title">月度结算批次</h3>
            <el-button type="primary" size="small" @click="previewSettlement">预览生成结算批次</el-button>
          </div>
          <el-table :data="settlements" size="small">
            <el-table-column label="批次号" width="200">
              <template #default="{ row }">{{ row.batchNo || row.periodKey }}</template>
            </el-table-column>
            <el-table-column label="批次总额" align="right" width="130">
              <template #default="{ row }"><span class="money">{{ fmtMoney(row.totalAmount) }}</span></template>
            </el-table-column>
            <el-table-column label="状态" width="120">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'APPROVED' ? 'success' : 'warning'">
                  {{ zhLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140">
              <template #default="{ row }">
                <el-button v-if="row.status === 'PREVIEW'" size="small" type="success" @click="approveSettlement(row.id)">确认释放</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="glass-panel panel-box">
          <h3 class="box-title">提现双审与线下打款登记</h3>
          <el-table :data="withdrawals" size="small">
            <el-table-column prop="withdrawalNo" label="提现单号" width="190" />
            <el-table-column prop="partnerId" label="伙伴ID" width="80" />
            <el-table-column label="申请金额" align="right" width="120">
              <template #default="{ row }"><span class="money">{{ fmtMoney(row.requestedAmount ?? row.amount) }}</span></template>
            </el-table-column>
            <el-table-column prop="accountSnapshotMasked" label="脱敏收款账户快照" />
            <el-table-column label="状态" width="140">
              <template #default="{ row }">
                <el-tag
                  :type="(row.state || row.status) === 'PAID' ? 'success' : (row.state || row.status) === 'PAYMENT_REVIEW' ? 'danger' : 'warning'"
                  size="small"
                >
                  {{ zhLabel(row.state || row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="260">
              <template #default="{ row }">
                <el-button v-if="(row.state || row.status) === 'REQUESTED' || (row.state || row.status) === 'PENDING_REVIEW'" size="small" type="primary" @click="approveWithdrawal(row.id)">审核通过</el-button>
                <el-button v-if="['REQUESTED', 'PENDING_REVIEW', 'PAYMENT_PENDING'].includes(row.state || row.status)" size="small" type="danger" plain @click="rejectWithdrawal(row.id)">拒绝</el-button>
                <el-button v-if="(row.state || row.status) === 'PAYMENT_PENDING' || (row.state || row.status) === 'APPROVED'" size="small" type="success" @click="recordPaymentPrompt(row)">登记已付款</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </section>

      <!-- 7. Reconciliation & Audit -->
      <section v-if="activeTab === 'reconciliation'" class="section-grid">
        <div class="glass-panel panel-box">
          <h3 class="box-title">不可变复式账本实时核对（借贷平衡 + 投影重建）</h3>
          <el-alert
            :title="reconciliation.healthy ? '账本完全平衡：所有复式分录求和恒为 0，余额投影与重建结果 100% 一致' : '发现账本异常，请立即核查'"
            :type="reconciliation.healthy ? 'success' : 'error'"
            show-icon
            :closable="false"
          />
          <p class="hint-line">
            核查伙伴数：{{ reconciliation.checkedPartners ?? 0 }} ｜ 核查时间(UTC)：{{ reconciliation.checkedAtUtc || reconciliation.checkedAt || '—' }}
          </p>
        </div>

        <div class="glass-panel panel-box">
          <h3 class="box-title">复式不可变账本对账单（借贷平衡明细 · 数据库触发器防篡改）</h3>
          <el-table :data="reconJournals" size="small" max-height="360">
            <el-table-column prop="journalNo" label="账本流水号" width="190" />
            <el-table-column label="业务类型" width="150">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">
                  {{ zhLabel(row.eventType || row.bizType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="partnerId" label="伙伴ID" width="75" />
            <el-table-column label="复式借贷分录明细">
              <template #default="{ row }">
                <div v-if="row.entries?.length" style="display:flex;flex-wrap:wrap;gap:6px;">
                  <el-tag
                    v-for="e in row.entries"
                    :key="e.id"
                    size="small"
                    :type="Number(e.signedAmount) >= 0 ? 'success' : 'info'"
                  >
                    {{ zhLabel(e.accountBucket) }}: {{ Number(e.signedAmount) >= 0 ? '+' : '' }}{{ e.signedAmount }}
                  </el-tag>
                  <el-tag size="small" type="primary">借贷净和={{ row.netSum }}</el-tag>
                </div>
                <span v-else class="money">{{ fmtMoney(row.amount) }} {{ row.remark ? '· ' + row.remark : '' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="对账状态" width="130">
              <template #default="{ row }">
                <el-tag v-if="row.reconciledFlag === 1" type="success" size="small">已核对</el-tag>
                <el-button v-else size="small" plain type="primary" @click="markJournal(row.id)">标记已核对</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="glass-panel panel-box">
          <h3 class="box-title">业务审计日志（自动脱敏）</h3>
          <el-table :data="audits" size="small" max-height="420">
            <el-table-column label="时间" width="175">
              <template #default="{ row }">{{ row.occurredAt || row.createdAt }}</template>
            </el-table-column>
            <el-table-column label="角色/操作人" width="120">
              <template #default="{ row }">{{ row.actorName || zhLabel(row.actorRole) }}</template>
            </el-table-column>
            <el-table-column label="动作" width="160">
              <template #default="{ row }">
                <span>{{ zhLabel(row.action) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="对象" width="120">
              <template #default="{ row }">{{ zhLabel(row.targetType) }}</template>
            </el-table-column>
            <el-table-column prop="targetId" label="对象ID" width="90" />
            <el-table-column prop="reason" label="原因/备注" />
          </el-table>
        </div>
      </section>

      <!-- 8. Tutorial Video & Help Center -->
      <section v-if="activeTab === 'help'">
        <AdminHelpCenter />
      </section>
    </main>

    <!-- Modals -->
    <el-dialog v-model="pwdDialog" title="修改当前登录密码" width="440px">
      <el-form :model="pwdForm" label-width="92px">
        <el-form-item label="当前密码">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入当前登录密码" />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少 8 位，建议含字母与数字" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="请再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialog = false">取消</el-button>
        <el-button type="primary" @click="submitChangePassword">确认修改</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="partnerDialog" title="新建渠道伙伴" width="500px">
      <el-form :model="partnerForm" label-width="96px">
        <el-form-item label="登录账号">
          <el-input v-model="partnerForm.username" placeholder="请输入伙伴登录账号（如 partner_c）" />
        </el-form-item>
        <el-form-item label="初始密码">
          <el-input v-model="partnerForm.password" type="password" show-password placeholder="至少 8 位安全密码" />
        </el-form-item>
        <el-form-item label="伙伴编码">
          <el-input v-model="partnerForm.code" placeholder="如：PRT-2026-003" />
        </el-form-item>
        <el-form-item label="姓名/主体">
          <el-input v-model="partnerForm.displayName" placeholder="请输入伙伴姓名或企业名称" />
        </el-form-item>
        <el-form-item label="伙伴类型">
          <el-select v-model="partnerForm.type" style="width:100%">
            <el-option label="个人业务员" value="INDIVIDUAL" />
            <el-option label="企业渠道商" value="ENTERPRISE" />
          </el-select>
        </el-form-item>
        <el-form-item label="合伙人职级">
          <el-select v-model="partnerForm.rankCode" style="width:100%">
            <el-option v-for="r in rankOptions" :key="r.rankCode" :label="r.label" :value="r.rankCode" />
          </el-select>
        </el-form-item>
        <el-form-item label="一级引荐人">
          <el-select v-model="partnerForm.referrerPartnerId" clearable placeholder="无（直属公司，选填）" style="width:100%">
            <el-option v-for="p in partners" :key="p.id" :label="`#${p.id} ${p.displayName} (${p.code})`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="账号状态">
          <el-select v-model="partnerForm.status" style="width:100%">
            <el-option label="正常启用" value="ACTIVE" />
            <el-option label="停用冻结" value="DISABLED" />
          </el-select>
        </el-form-item>
        <el-form-item label="风控冻结">
          <el-switch v-model="partnerForm.riskFrozen" active-text="冻结提现/报备" inactive-text="正常" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="partnerDialog = false">取消</el-button>
        <el-button type="primary" @click="createPartner">创建伙伴</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editPartnerDialog" title="编辑渠道伙伴信息" width="500px">
      <el-form :model="editPartnerForm" label-width="96px">
        <el-form-item label="伙伴 ID">
          <el-input :model-value="String(editPartnerForm.id || '')" disabled />
        </el-form-item>
        <el-form-item label="伙伴编码">
          <el-input v-model="editPartnerForm.code" placeholder="如：PRT-DEMO-A" />
        </el-form-item>
        <el-form-item label="姓名/主体">
          <el-input v-model="editPartnerForm.displayName" placeholder="请输入伙伴姓名或企业名称" />
        </el-form-item>
        <el-form-item label="伙伴类型">
          <el-select v-model="editPartnerForm.type" style="width:100%">
            <el-option label="个人业务员" value="INDIVIDUAL" />
            <el-option label="企业渠道商" value="ENTERPRISE" />
          </el-select>
        </el-form-item>
        <el-form-item label="合伙人职级">
          <el-select v-model="editPartnerForm.rankCode" style="width:100%">
            <el-option v-for="r in rankOptions" :key="r.rankCode" :label="r.label" :value="r.rankCode" />
          </el-select>
        </el-form-item>
        <el-form-item label="一级引荐人">
          <el-select v-model="editPartnerForm.referrerPartnerId" clearable placeholder="无（直属公司，选填）" style="width:100%">
            <el-option
              v-for="p in partners.filter((x: any) => x.id !== editPartnerForm.id)"
              :key="p.id"
              :label="`#${p.id} ${p.displayName} (${p.code})`"
              :value="p.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="账号状态">
          <el-select v-model="editPartnerForm.status" style="width:100%">
            <el-option label="正常启用" value="ACTIVE" />
            <el-option label="停用冻结" value="DISABLED" />
          </el-select>
        </el-form-item>
        <el-form-item label="风控冻结">
          <el-switch v-model="editPartnerForm.riskFrozen" active-text="冻结提现/报备" inactive-text="正常" />
        </el-form-item>
        <el-form-item label="重置密码">
          <el-input v-model="editPartnerForm.newPassword" type="password" show-password placeholder="留空表示不修改密码（至少8位）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editPartnerDialog = false">取消</el-button>
        <el-button type="primary" @click="saveEditPartner">保存修改</el-button>
      </template>
    </el-dialog>

    <el-drawer
      v-model="partnerDetailDrawer"
      :title="`渠道伙伴全景档案 · #${partnerDetail?.partner?.id ?? ''} ${partnerDetail?.partner?.displayName ?? ''}`"
      size="780px"
    >
      <div v-if="partnerDetailLoading" style="padding:24px;text-align:center;color:#64748b;">正在加载伙伴档案...</div>
      <div v-else-if="partnerDetail" class="detail-stack">
        <!-- Basic Profile -->
        <div class="detail-card">
          <div class="detail-head">
            <div>
              <strong class="detail-name">{{ partnerDetail.partner?.displayName }}</strong>
              <el-tag size="small" type="primary" style="margin-left:8px;">ID: {{ partnerDetail.partner?.id }}</el-tag>
              <el-tag size="small" effect="light" style="margin-left:6px;">
                {{ zhLabel(partnerDetail.partner?.rankCode || 'BRONZE') }}
              </el-tag>
              <el-tag size="small" :type="partnerDetail.partner?.status === 'ACTIVE' ? 'success' : 'danger'" style="margin-left:6px;">
                {{ zhLabel(partnerDetail.partner?.status) }}
              </el-tag>
            </div>
            <el-button size="small" type="primary" plain @click="openEditPartner(partnerDetail.partner)">编辑资料</el-button>
          </div>
          <div class="detail-meta-grid">
            <div><span>伙伴编码：</span><b>{{ partnerDetail.partner?.code }}</b></div>
            <div><span>登录账号：</span><b>{{ partnerDetail.username || '—' }}</b></div>
            <div><span>伙伴类型：</span><b>{{ partnerDetail.partner?.type === 'ENTERPRISE' ? '企业渠道商' : '个人业务员' }}</b></div>
            <div><span>风控状态：</span><b>{{ partnerDetail.partner?.riskFrozen ? '风控冻结' : '正常' }}</b></div>
            <div>
              <span>一级引荐人：</span>
              <b>{{ partnerDetail.referrer ? `#${partnerDetail.referrer.id} ${partnerDetail.referrer.displayName}` : '无（直属公司）' }}</b>
            </div>
            <div>
              <span>报备额度：</span>
              <b>{{ partnerDetail.incentive?.activeCustomerCount ?? (partnerDetail.customers?.length || 0) }} / {{ partnerDetail.incentive?.currentRank?.maxActiveClaims ?? 10 }}</b>
            </div>
          </div>
        </div>

        <!-- Financial & Commission Balances -->
        <div class="bal-grid">
          <div class="bal-box bal-primary">
            <div class="bal-label">可提现余额</div>
            <div class="bal-val money">{{ fmtMoney(partnerDetail.balance?.available) }}</div>
          </div>
          <div class="bal-box">
            <div class="bal-label">待结算佣金</div>
            <div class="bal-val money">{{ fmtMoney(partnerDetail.balance?.pending) }}</div>
          </div>
          <div class="bal-box">
            <div class="bal-label">提现冻结中</div>
            <div class="bal-val money">{{ fmtMoney(partnerDetail.balance?.frozen) }}</div>
          </div>
          <div class="bal-box">
            <div class="bal-label">累计已发放</div>
            <div class="bal-val money">{{ fmtMoney(partnerDetail.balance?.paid) }}</div>
          </div>
          <div class="bal-box">
            <div class="bal-label">退款待抵扣</div>
            <div class="bal-val money">{{ fmtMoney(partnerDetail.balance?.recovery) }}</div>
          </div>
          <div class="bal-box">
            <div class="bal-label">累计扣减</div>
            <div class="bal-val money">{{ fmtMoney(partnerDetail.balance?.deduction) }}</div>
          </div>
        </div>

        <!-- Tabs for Customers, Orders, Withdrawals/Journals, Claims, Mentees/Payees -->
        <el-tabs v-model="partnerDetailTab">
          <el-tab-pane :label="`名下客户 (${partnerDetail.customers?.length || 0})`" name="customers">
            <el-table :data="partnerDetail.customers || []" size="small" empty-text="暂无归属客户">
              <el-table-column prop="id" label="ID" width="65" />
              <el-table-column prop="customerCode" label="客户编码" width="130" />
              <el-table-column prop="legalName" label="客户名称" min-width="180" />
              <el-table-column prop="industry" label="行业" width="100" />
              <el-table-column prop="region" label="地区" width="90" />
              <el-table-column label="状态/保护期" width="120">
                <template #default="{ row }">
                  <el-tag size="small" type="primary" effect="plain">
                    {{ zhLabel(row.protectionStage || row.status || 'ACTIVE') }}
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane :label="`关联订单 (${partnerDetail.orders?.length || 0})`" name="orders">
            <el-table :data="partnerDetail.orders || []" size="small" empty-text="暂无关联订单">
              <el-table-column prop="orderNo" label="订单号" width="155" />
              <el-table-column prop="projectName" label="项目名称" min-width="160" />
              <el-table-column label="订单总额" align="right" width="115">
                <template #default="{ row }"><span class="money">{{ fmtMoney(row.totalAmount ?? row.grossAmount) }}</span></template>
              </el-table-column>
              <el-table-column label="已回款" align="right" width="115">
                <template #default="{ row }"><span class="money">{{ fmtMoney(row.receivedAmount) }}</span></template>
              </el-table-column>
              <el-table-column label="预计佣金" align="right" width="110">
                <template #default="{ row }"><span class="money text-klein">{{ fmtMoney(row.expectedCommission) }}</span></template>
              </el-table-column>
              <el-table-column label="状态" width="105">
                <template #default="{ row }">
                  <el-tag size="small">{{ zhLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane :label="`提现与佣金流水 (${(partnerDetail.withdrawals?.length || 0) + (partnerDetail.journals?.length || 0)})`" name="finance">
            <div class="sub-sec-title">提现记录</div>
            <el-table :data="partnerDetail.withdrawals || []" size="small" empty-text="暂无提现记录" style="margin-bottom:14px;">
              <el-table-column prop="withdrawalNo" label="提现单号" width="160" />
              <el-table-column label="金额" align="right" width="120">
                <template #default="{ row }"><span class="money">{{ fmtMoney(row.requestedAmount ?? row.amount) }}</span></template>
              </el-table-column>
              <el-table-column label="状态" width="130">
                <template #default="{ row }">
                  <el-tag size="small">{{ zhLabel(row.state || row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="createdAt" label="申请时间" />
            </el-table>

            <div class="sub-sec-title">佣金复式账本流水</div>
            <el-table :data="partnerDetail.journals || []" size="small" empty-text="暂无佣金流水">
              <el-table-column prop="journalNo" label="流水号" width="150" />
              <el-table-column label="业务类型" width="145">
                <template #default="{ row }">
                  <span>{{ zhLabel(row.eventType || row.bizType) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="金额" align="right" width="110">
                <template #default="{ row }"><span class="money text-klein">{{ fmtMoney(row.amount) }}</span></template>
              </el-table-column>
              <el-table-column label="备注">
                <template #default="{ row }">{{ row.remark || row.reason || '—' }}</template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane :label="`客户报备 (${partnerDetail.claims?.length || 0})`" name="claims">
            <el-table :data="partnerDetail.claims || []" size="small" empty-text="暂无报备记录">
              <el-table-column prop="id" label="ID" width="60" />
              <el-table-column prop="submittedName" label="报备客户名称" min-width="150" />
              <el-table-column prop="projectName" label="项目名称" min-width="140" />
              <el-table-column prop="contactName" label="联系人" width="85" />
              <el-table-column label="预算" align="right" width="100">
                <template #default="{ row }">
                  <span v-if="row.budgetAmount" class="money">{{ fmtMoney(row.budgetAmount) }}</span>
                  <span v-else>—</span>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="105">
                <template #default="{ row }">
                  <el-tag size="small">{{ zhLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane :label="`培育伙伴与收款账户`" name="network">
            <div class="sub-sec-title">直接培育伙伴（一级引荐 · 共 {{ partnerDetail.mentees?.length || 0 }} 人）</div>
            <el-table :data="partnerDetail.mentees || []" size="small" empty-text="暂无直接培育伙伴" style="margin-bottom:14px;">
              <el-table-column prop="id" label="ID" width="65" />
              <el-table-column prop="code" label="编码" width="130" />
              <el-table-column prop="displayName" label="伙伴名称" />
              <el-table-column label="职级" width="110">
                <template #default="{ row }">
                  <span>{{ zhLabel(row.rankCode || 'BRONZE') }}</span>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="95">
                <template #default="{ row }">
                  <span>{{ zhLabel(row.status) }}</span>
                </template>
              </el-table-column>
            </el-table>

            <div class="sub-sec-title">已登记收款账户（脱敏展示）</div>
            <el-table :data="partnerDetail.payees || []" size="small" empty-text="暂无收款账户">
              <el-table-column prop="holder" label="户名" width="100" />
              <el-table-column prop="bank" label="开户行" width="140" />
              <el-table-column prop="accountMasked" label="卡号（脱敏）" />
              <el-table-column label="审核状态" width="100">
                <template #default="{ row }">
                  <el-tag size="small" :type="row.status === 'VERIFIED' ? 'success' : 'warning'">{{ zhLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="120">
                <template #default="{ row }">
                  <template v-if="row.status !== 'VERIFIED'">
                    <el-button size="small" type="success" link @click="verifyPayee(row.id, true)">核验通过</el-button>
                    <el-button size="small" type="danger" link @click="verifyPayee(row.id, false)">驳回</el-button>
                  </template>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </div>
    </el-drawer>

    <el-dialog v-model="productDialog" :title="productForm.id ? '编辑产品信息' : '新增产品'" width="500px">
      <el-form :model="productForm" label-width="96px">
        <el-form-item label="产品编码"><el-input v-model="productForm.sku" :disabled="Boolean(productForm.id)" placeholder="如：EJET-XC-005" /></el-form-item>
        <el-form-item label="产品名称"><el-input v-model="productForm.name" placeholder="请输入产品或解决方案全称" /></el-form-item>
        <el-form-item label="产品类别">
          <el-select v-model="productForm.categoryId" placeholder="请选择产品类别" style="width:100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="计量单位"><el-input v-model="productForm.unit" placeholder="如：台 / 套 / 项" /></el-form-item>
        <el-form-item label="对外售价"><el-input-number v-model="productForm.externalPrice" :min="0" :step="100" /></el-form-item>
        <el-form-item label="内部成本"><el-input-number v-model="productForm.internalCost" :min="0" :step="100" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="productDialog = false">取消</el-button>
        <el-button type="primary" @click="saveProduct">{{ productForm.id ? '保存修改' : '确认新增' }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="categoryDialog" :title="categoryForm.id ? '编辑产品类别' : '新增自定义产品类别'" width="440px">
      <el-form :model="categoryForm" label-width="92px">
        <el-form-item label="类别名称">
          <el-input v-model="categoryForm.name" placeholder="如：电脑硬件 / 服务器 / 软件 / 系统集成 / 广告 / 云服务" />
        </el-form-item>
        <el-form-item label="排序权重">
          <el-input-number v-model="categoryForm.sortOrder" :min="1" :max="999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="categoryDialog = false">取消</el-button>
        <el-button type="primary" @click="saveCategory">保存类别</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="rankDialog" :title="rankForm.isEdit ? '编辑渠道伙伴级别' : '新增自定义伙伴级别'" width="480px">
      <el-form :model="rankForm" label-width="112px">
        <el-form-item label="级别编码">
          <el-input v-model="rankForm.rankCode" :disabled="rankForm.isEdit" placeholder="如：DIAMOND（大写字母）" />
        </el-form-item>
        <el-form-item label="级别名称">
          <el-input v-model="rankForm.rankName" placeholder="如：普通伙伴 / 铜牌伙伴 / 银牌伙伴 / 金牌伙伴" />
        </el-form-item>
        <el-form-item label="累计回款门槛(元)">
          <el-input-number v-model="rankForm.minReceivedSales" :min="0" :step="100000" style="width:100%" />
        </el-form-item>
        <el-form-item label="客户报备额度">
          <el-input-number v-model="rankForm.maxActiveClaims" :min="1" :max="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rankDialog = false">取消</el-button>
        <el-button type="primary" @click="saveRank">保存级别</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="ruleDialog" :title="ruleForm.id ? '编辑自定义佣金规则' : '新建自定义佣金规则'" width="540px">
      <el-form :model="ruleForm" label-width="110px">
        <el-form-item label="适用维度">
          <el-select v-model="ruleForm.scope" style="width:100%">
            <el-option label="伙伴 + 指定产品（优先级1·最高）" value="PARTNER_PRODUCT" />
            <el-option label="伙伴 + 产品类别（优先级2）" value="PARTNER_CATEGORY" />
            <el-option label="伙伴默认规则（优先级3）" value="PARTNER_DEFAULT" />
            <el-option label="伙伴级别 + 指定产品（优先级4）" value="RANK_PRODUCT" />
            <el-option label="伙伴级别 + 产品类别（优先级5）" value="RANK_CATEGORY" />
            <el-option label="伙伴级别默认（优先级6）" value="RANK_DEFAULT" />
            <el-option label="产品类别默认（优先级7）" value="CATEGORY_DEFAULT" />
            <el-option label="平台全局默认（优先级8·兜底）" value="PLATFORM_DEFAULT" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="ruleForm.scope.startsWith('PARTNER_')" label="指定渠道伙伴">
          <el-select v-model="ruleForm.partnerId" clearable placeholder="请选择渠道伙伴" style="width:100%">
            <el-option v-for="p in partners" :key="p.id" :label="`#${p.id} ${p.displayName} (${p.code})`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="ruleForm.scope.startsWith('RANK_')" label="渠道伙伴级别">
          <el-select v-model="ruleForm.rankCode" clearable placeholder="请选择伙伴级别（普通/铜牌/银牌/金牌）" style="width:100%">
            <el-option v-for="r in rankOptions" :key="r.rankCode" :label="r.label" :value="r.rankCode" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="ruleForm.scope.includes('CATEGORY')" label="产品类别">
          <el-select v-model="ruleForm.categoryId" clearable placeholder="请选择产品类别（电脑硬件/服务器/软件/系统集成/广告等）" style="width:100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="ruleForm.scope.endsWith('_PRODUCT')" label="指定产品">
          <el-select v-model="ruleForm.productId" clearable placeholder="请选择具体产品" style="width:100%">
            <el-option v-for="p in products" :key="p.id" :label="`${p.sku} · ${p.name}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="计提模式">
          <el-select v-model="ruleForm.calcMode" style="width:100%">
            <el-option label="按成交额固定比例" value="FIXED_RATE" />
            <el-option label="按毛利/净利分成（含红线保护）" value="GROSS_PROFIT_RATE" />
          </el-select>
        </el-form-item>
        <el-form-item label="计佣口径">
          <el-select v-model="ruleForm.basisType" style="width:100%">
            <el-option label="含税成交额" value="TAX_INCLUDED" />
            <el-option label="未税成交额" value="TAX_EXCLUDED" />
          </el-select>
        </el-form-item>
        <el-form-item label="佣金费率(0-1)">
          <el-input-number v-model="ruleForm.rate" :min="0" :max="0.5" :step="0.01" :precision="4" />
          <span style="margin-left:10px;color:#002fa7;font-weight:600;">{{ (Number(ruleForm.rate || 0) * 100).toFixed(2) }}%</span>
        </el-form-item>
        <template v-if="ruleForm.calcMode === 'GROSS_PROFIT_RATE'">
          <el-form-item label="毛利率红线">
            <el-input-number v-model="ruleForm.minMarginRate" :min="0" :max="0.9" :step="0.05" :precision="2" />
          </el-form-item>
          <el-form-item label="破红线折算系数">
            <el-input-number v-model="ruleForm.belowLineFactor" :min="0" :max="1" :step="0.1" :precision="2" />
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="ruleDialog = false">取消</el-button>
        <el-button type="primary" @click="saveRule">{{ ruleForm.id ? '保存修改' : '保存草稿' }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="orderDialog" title="新建草稿销售订单" width="520px">
      <el-form :model="orderForm" label-width="95px">
        <el-form-item label="客户">
          <el-select v-model="orderForm.customerId" style="width:100%">
            <el-option v-for="c in customers" :key="c.id" :label="c.legalName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="项目名称"><el-input v-model="orderForm.projectName" /></el-form-item>
        <el-form-item label="产品">
          <el-select v-model="orderForm.productId" style="width:100%">
            <el-option v-for="p in products" :key="p.id" :label="`${p.name} (${fmtMoney(p.externalPrice)})`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="数量"><el-input-number v-model="orderForm.quantity" :min="1" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="orderDialog = false">取消</el-button>
        <el-button type="primary" @click="createOrder">创建草稿</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="receiptDialog" title="录入客户回款单" width="460px">
      <el-form :model="receiptForm" label-width="95px">
        <el-form-item label="订单ID"><el-input v-model="receiptForm.orderId" disabled /></el-form-item>
        <el-form-item label="回款金额"><el-input-number v-model="receiptForm.amount" :min="0.01" :step="1000" /></el-form-item>
        <el-form-item label="外部凭证号"><el-input v-model="receiptForm.externalRef" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="receiptDialog = false">取消</el-button>
        <el-button type="primary" @click="createReceipt">提交回款</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api, { fmtMoney } from './api/client'
import WinWinTechBg from './components/WinWinTechBg.vue'
import AdminDashboardCharts from './components/AdminDashboardCharts.vue'
import AdminHelpCenter from './components/AdminHelpCenter.vue'
import { zhLabel, zhTip, zhRoles } from './utils/zhLabels'

const logoDark = `${import.meta.env.BASE_URL}ejet-logo-dark.png`
const logoLight = `${import.meta.env.BASE_URL}ejet-logo.png`

const token = ref(localStorage.getItem('ejet_admin_token') || '')
const user = ref<any>(JSON.parse(localStorage.getItem('ejet_admin_user') || 'null'))
const loading = ref(false)
const savedAdminUser = localStorage.getItem('ejet_admin_saved_username') || ''
const loginForm = ref({ username: savedAdminUser, password: '' })
const rememberAccount = ref(true)
const showPassword = ref(false)
const activeTab = ref('dashboard')

const pwdDialog = ref(false)
const pwdForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })
function openPwdDialog() {
  pwdForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  pwdDialog.value = true
}
async function submitChangePassword() {
  if (!pwdForm.value.oldPassword || !pwdForm.value.newPassword) {
    ElMessage.warning('请填写当前密码与新密码')
    return
  }
  if (pwdForm.value.newPassword.length < 8) {
    ElMessage.warning('新密码长度至少为 8 位')
    return
  }
  if (pwdForm.value.newPassword !== pwdForm.value.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  try {
    await api.post('/auth/password', {
      oldPassword: pwdForm.value.oldPassword,
      newPassword: pwdForm.value.newPassword
    })
    ElMessage.success('密码已修改，请妥善保管新密码')
    pwdDialog.value = false
  } catch (e: any) {
    ElMessage.error(e.message || '修改密码失败')
  }
}

function downloadCsv(filename: string, headers: string[], rows: (string | number)[][]) {
  const csv = '\uFEFF' + [headers, ...rows]
    .map((r) => r.map((c) => `"${String(c ?? '').replace(/"/g, '""')}"`).join(','))
    .join('\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = `${filename}_${new Date().toISOString().slice(0, 10)}.csv`
  a.click()
  URL.revokeObjectURL(a.href)
  ElMessage.success('CSV 报表已生成下载')
}

function exportCurrentCsv() {
  if (activeTab.value === 'partners') {
    downloadCsv(
      'ejet_partners',
      ['ID', '伙伴编码', '姓名/主体', '类型', '职级', '状态', '风控冻结'],
      partners.value.map((p: any) => [p.id, p.code, p.displayName, zhLabel(p.type), zhLabel(p.rankCode), zhLabel(p.status), p.riskFrozen ? '是' : '否'])
    )
  } else if (activeTab.value === 'orders') {
    downloadCsv(
      'ejet_orders',
      ['订单号', '项目名称', '客户', '渠道伙伴', '合同额', '已回款', '预计佣金', '状态'],
      orders.value.map((o: any) => [o.orderNo, o.projectName || '', o.customerName || '', o.partnerName || '', o.grossAmount ?? o.totalAmount ?? 0, o.receivedAmount ?? 0, o.expectedCommission ?? 0, zhLabel(o.status)])
    )
  } else if (activeTab.value === 'withdrawals') {
    downloadCsv(
      'ejet_withdrawals',
      ['提现单号', '渠道伙伴', '提现金额', '状态', '收款账户快照', '申请时间'],
      withdrawals.value.map((w: any) => [w.withdrawalNo, w.partnerName || '', w.requestedAmount ?? w.amount ?? 0, zhLabel(w.state || w.status), w.accountSnapshotMasked || '', w.createdAt || ''])
    )
  } else if (activeTab.value === 'reconciliation') {
    downloadCsv(
      'ejet_ledger_journals',
      ['流水号', '事件类型', '发生时间', '原因/摘要', '对账状态'],
      reconJournals.value.map((j: any) => [j.journalNo, zhLabel(j.eventType || j.bizType), j.occurredAt || j.createdAt || '', j.reason || j.remark || '', j.reconciledFlag === 1 ? '已核对' : '未核对'])
    )
  }
}

function onForgotPassword() {
  ElMessage.info('请联系公司系统管理员重置密码，或联系技术支持 QQ: 26881858')
}

const navItems = [
  { key: 'dashboard', label: '经营工作台' },
  { key: 'partners', label: '渠道伙伴' },
  { key: 'claims', label: '客户与报备' },
  { key: 'products', label: '产品与规则' },
  { key: 'orders', label: '订单与回款' },
  { key: 'withdrawals', label: '结算与提现' },
  { key: 'reconciliation', label: '账本对账与审计' },
  { key: 'help', label: '教学与帮助' }
]
const currentTitle = computed(() => navItems.find((i) => i.key === activeTab.value)?.label || '经营工作台')

const dash = ref<any>({})
const partners = ref<any[]>([])
const categories = ref<any[]>([])
const ranks = ref<any[]>([])
const claims = ref<any[]>([])
const customers = ref<any[]>([])
const products = ref<any[]>([])
const rules = ref<any[]>([])
const orders = ref<any[]>([])
const receipts = ref<any[]>([])
const settlements = ref<any[]>([])
const withdrawals = ref<any[]>([])
const reconciliation = ref<any>({ healthy: true })
const reconJournals = ref<any[]>([])
const audits = ref<any[]>([])

const rankOptions = computed(() => {
  const list = ranks.value.length
    ? ranks.value
    : [
        { rankCode: 'NORMAL', rankName: '普通伙伴', minReceivedSales: 0 },
        { rankCode: 'BRONZE', rankName: '铜牌伙伴', minReceivedSales: 500000 },
        { rankCode: 'SILVER', rankName: '银牌伙伴', minReceivedSales: 1000000 },
        { rankCode: 'GOLD', rankName: '金牌伙伴', minReceivedSales: 2000000 }
      ]
  return list.map((r: any) => ({
    rankCode: r.rankCode,
    label: Number(r.minReceivedSales) > 0
      ? `${r.rankName}（${Math.round(Number(r.minReceivedSales) / 10000)}万以上）`
      : `${r.rankName}（默认）`
  }))
})

const partnerDialog = ref(false)
const partnerForm = ref({
  username: '',
  password: '',
  displayName: '',
  code: '',
  type: 'INDIVIDUAL',
  rankCode: 'NORMAL',
  riskFrozen: false,
  status: 'ACTIVE',
  referrerPartnerId: undefined as number | undefined
})
const productDialog = ref(false)
const productForm = ref({ id: 0, sku: '', name: '', categoryId: 1, unit: '套', externalPrice: 10000, internalCost: 5000 })
const categoryDialog = ref(false)
const categoryForm = ref({ id: 0, name: '', sortOrder: 10 })
const rankDialog = ref(false)
const rankForm = ref({ isEdit: false, rankCode: '', rankName: '', minReceivedSales: 0, maxActiveClaims: 30 })
const ruleDialog = ref(false)
const ruleForm = ref({
  id: 0,
  scope: 'RANK_CATEGORY',
  calcMode: 'FIXED_RATE',
  rate: 0.08,
  partnerId: undefined as number | undefined,
  rankCode: 'GOLD' as string | undefined,
  categoryId: 1 as number | undefined,
  productId: undefined as number | undefined,
  basisType: 'TAX_INCLUDED',
  minMarginRate: 0.15,
  belowLineFactor: 0.5
})
const orderDialog = ref(false)
const orderForm = ref({ customerId: undefined as any, projectName: '', productId: undefined as any, quantity: 1 })
const receiptDialog = ref(false)
const receiptForm = ref({ orderId: 0, amount: 10000, externalRef: '' })

function openCreatePartner() {
  partnerForm.value = {
    username: '',
    password: '',
    displayName: '',
    code: '',
    type: 'INDIVIDUAL',
    rankCode: 'NORMAL',
    riskFrozen: false,
    status: 'ACTIVE',
    referrerPartnerId: undefined
  }
  partnerDialog.value = true
}

async function doLogin() {
  loading.value = true
  try {
    const res: any = await api.post('/auth/login', loginForm.value)
    token.value = res.data.token
    user.value = res.data.user
    localStorage.setItem('ejet_admin_token', token.value)
    localStorage.setItem('ejet_admin_user', JSON.stringify(user.value))
    if (rememberAccount.value) {
      localStorage.setItem('ejet_admin_saved_username', loginForm.value.username)
    } else {
      localStorage.removeItem('ejet_admin_saved_username')
    }
    ElMessage.success('登录成功')
    await refreshCurrent()
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function doLogout() {
  try { await api.post('/auth/logout') } catch {}
  token.value = ''
  user.value = null
  localStorage.removeItem('ejet_admin_token')
  localStorage.removeItem('ejet_admin_user')
}

async function switchTab(key: string) {
  activeTab.value = key
  await refreshCurrent()
}

async function refreshCurrent() {
  if (!token.value) return
  try {
    if (activeTab.value === 'dashboard') {
      dash.value = (await api.get('/admin/dashboard') as any).data
    } else if (activeTab.value === 'partners') {
      partners.value = (await api.get('/admin/partners') as any).data
      try { ranks.value = (await api.get('/admin/incentives/ranks') as any).data } catch {}
    } else if (activeTab.value === 'claims') {
      claims.value = (await api.get('/admin/claims') as any).data
      customers.value = (await api.get('/admin/customers') as any).data
    } else if (activeTab.value === 'products') {
      categories.value = (await api.get('/admin/categories') as any).data
      ranks.value = (await api.get('/admin/incentives/ranks') as any).data
      products.value = (await api.get('/admin/products') as any).data
      rules.value = (await api.get('/admin/rules') as any).data
      partners.value = (await api.get('/admin/partners') as any).data
    } else if (activeTab.value === 'orders') {
      orders.value = (await api.get('/admin/orders') as any).data
      receipts.value = (await api.get('/admin/receipts') as any).data
      customers.value = (await api.get('/admin/customers') as any).data
      products.value = (await api.get('/admin/products') as any).data
    } else if (activeTab.value === 'withdrawals') {
      settlements.value = (await api.get('/admin/settlements') as any).data
      withdrawals.value = (await api.get('/admin/withdrawals') as any).data
    } else if (activeTab.value === 'reconciliation') {
      reconciliation.value = (await api.get('/admin/reconciliation') as any).data
      reconJournals.value = (await api.get('/admin/reconciliation/journals') as any).data
      audits.value = (await api.get('/admin/audit-logs') as any).data
    }
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

async function markJournal(journalId: number) {
  try {
    await api.post(`/admin/reconciliation/journals/${journalId}/mark`, { reconciledFlag: 1, remark: '财务已核对' })
    ElMessage.success('已标记核对完成')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

const editPartnerDialog = ref(false)
const editPartnerForm = ref({
  id: 0,
  code: '',
  displayName: '',
  type: 'INDIVIDUAL',
  rankCode: 'BRONZE',
  riskFrozen: false,
  status: 'ACTIVE',
  referrerPartnerId: undefined as number | undefined,
  newPassword: ''
})
const partnerDetailDrawer = ref(false)
const partnerDetailLoading = ref(false)
const partnerDetail = ref<any>(null)
const partnerDetailTab = ref('customers')

function openEditPartner(row: any) {
  if (!row) return
  editPartnerForm.value = {
    id: row.id,
    code: row.code || '',
    displayName: row.displayName || '',
    type: row.type || 'INDIVIDUAL',
    rankCode: row.rankCode || 'BRONZE',
    riskFrozen: Boolean(row.riskFrozen),
    status: row.status || 'ACTIVE',
    referrerPartnerId: row.referrerPartnerId || undefined,
    newPassword: ''
  }
  editPartnerDialog.value = true
}

async function saveEditPartner() {
  try {
    const id = editPartnerForm.value.id
    await api.put(`/admin/partners/${id}`, {
      code: editPartnerForm.value.code,
      displayName: editPartnerForm.value.displayName,
      type: editPartnerForm.value.type,
      rankCode: editPartnerForm.value.rankCode,
      riskFrozen: editPartnerForm.value.riskFrozen,
      status: editPartnerForm.value.status,
      referrerPartnerId: editPartnerForm.value.referrerPartnerId || null,
      newPassword: editPartnerForm.value.newPassword || null
    })
    ElMessage.success('伙伴信息已更新')
    editPartnerDialog.value = false
    await refreshCurrent()
    if (partnerDetailDrawer.value && partnerDetail.value?.partner?.id === id) {
      await openPartnerDetail(id)
    }
  } catch (e: any) { ElMessage.error(e.message) }
}

async function openPartnerDetail(id: number) {
  partnerDetailDrawer.value = true
  partnerDetailLoading.value = true
  partnerDetailTab.value = 'customers'
  try {
    partnerDetail.value = (await api.get(`/admin/partners/${id}/detail`) as any).data
  } catch (e: any) {
    ElMessage.error(e.message)
    partnerDetailDrawer.value = false
  } finally {
    partnerDetailLoading.value = false
  }
}

async function createPartner() {
  try {
    await api.post('/admin/partners', partnerForm.value)
    ElMessage.success('伙伴创建成功')
    partnerDialog.value = false
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function togglePartner(row: any) {
  const next = row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  try {
    await api.post(`/admin/partners/${row.id}/status`, { status: next, reason: '后台状态调整' })
    ElMessage.success('状态已更新')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function bindReferrerPrompt(row: any) {
  const { value } = await ElMessageBox.prompt('请输入合规一级引荐人伙伴 ID（仅限 1 级直推，禁止多层）', '绑定一级培育引荐人').catch(() => ({ value: '' }))
  if (!value) return
  try {
    await api.post(`/admin/partners/${row.id}/referrer`, { referrerPartnerId: Number(value), validMonths: 12 })
    ElMessage.success('已绑定合规一级引荐人（有效期 12 个月）')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function runTierBonus() {
  try {
    const res: any = await api.post('/admin/incentives/tier-bonus/run', {})
    const cnt = res.data?.awarded?.length ?? 0
    ElMessage.success(`月度阶梯冲刺奖执行完成，共发放 ${cnt} 位达标伙伴`)
  } catch (e: any) { ElMessage.error(e.message) }
}

async function approveClaim(id: number) {
  try {
    await api.post(`/admin/claims/${id}/approve`, { reason: '核查无误批准归属' })
    ElMessage.success('报备已批准')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function rejectClaim(id: number) {
  const { value } = await ElMessageBox.prompt('请输入驳回原因', '驳回报备').catch(() => ({ value: '' }))
  if (!value) return
  try {
    await api.post(`/admin/claims/${id}/reject`, { reason: value })
    ElMessage.success('已驳回')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function transferCustomerPrompt(row: any) {
  const { value } = await ElMessageBox.prompt('请输入新归属伙伴ID（留空转公司自有）', '客户归属转移').catch(() => ({ value: null }))
  if (value === null) return
  try {
    await api.post(`/admin/customers/${row.id}/transfer`, {
      newPartnerId: value ? Number(value) : null,
      reason: '管理员审批归属转移'
    })
    ElMessage.success('归属转移完成')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function promoteCustomerOpp(row: any) {
  try {
    await api.post(`/admin/customers/${row.id}/promote-opp`, { days: 180, reason: '管理员确认升级商机保护期' })
    ElMessage.success('已升级为商机保护期')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function verifyPayee(id: number, approve: boolean) {
  try {
    await api.post(`/admin/payees/${id}/verify`, { approve, reason: approve ? '财务实名核验通过' : '收款信息有误驳回' })
    ElMessage.success(approve ? '收款账户已核验通过' : '收款账户已驳回')
    if (partnerDetail.value?.partner?.id) {
      await openPartnerDetail(partnerDetail.value.partner.id)
    }
  } catch (e: any) { ElMessage.error(e.message) }
}

function openProductDialog(row?: any) {
  if (row) {
    productForm.value = {
      id: row.id,
      sku: row.sku || '',
      name: row.name || '',
      categoryId: row.categoryId || categories.value[0]?.id || 1,
      unit: row.unit || '套',
      externalPrice: Number(row.externalPrice ?? 0),
      internalCost: Number(row.internalCost ?? 0)
    }
  } else {
    productForm.value = {
      id: 0,
      sku: '',
      name: '',
      categoryId: categories.value[0]?.id || 1,
      unit: '套',
      externalPrice: 10000,
      internalCost: 5000
    }
  }
  productDialog.value = true
}

async function saveProduct() {
  try {
    if (productForm.value.id) {
      await api.put(`/admin/products/${productForm.value.id}`, productForm.value)
      ElMessage.success('产品信息已更新')
    } else {
      await api.post('/admin/products', productForm.value)
      ElMessage.success('产品已新增')
    }
    productDialog.value = false
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

function categoryName(categoryId?: number | null): string {
  if (!categoryId) return '—'
  const c = categories.value.find((x: any) => x.id === categoryId)
  return c ? c.name : `类别 #${categoryId}`
}

function formatRuleTarget(row: any): string {
  const parts: string[] = []
  if (row.partnerId) {
    const p = partners.value.find((x: any) => x.id === row.partnerId)
    parts.push(`伙伴：${p ? p.displayName : '#' + row.partnerId}`)
  }
  if (row.rankCode) {
    const r = ranks.value.find((x: any) => x.rankCode === row.rankCode)
    parts.push(`级别：${r ? r.rankName : zhLabel(row.rankCode)}`)
  }
  if (row.categoryId) {
    parts.push(`类别：${categoryName(row.categoryId)}`)
  }
  if (row.productId) {
    const prod = products.value.find((x: any) => x.id === row.productId)
    parts.push(`产品：${prod ? prod.name : '#' + row.productId}`)
  }
  return parts.length ? parts.join(' ＋ ') : '全平台所有伙伴与产品'
}

function openCategoryDialog(row?: any) {
  categoryForm.value = row
    ? { id: row.id, name: row.name, sortOrder: row.sortOrder ?? 10 }
    : { id: 0, name: '', sortOrder: categories.value.length + 1 }
  categoryDialog.value = true
}

async function saveCategory() {
  try {
    if (categoryForm.value.id) {
      await api.put(`/admin/categories/${categoryForm.value.id}`, categoryForm.value)
      ElMessage.success('产品类别已更新')
    } else {
      await api.post('/admin/categories', categoryForm.value)
      ElMessage.success('自定义产品类别已新增')
    }
    categoryDialog.value = false
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

function openRankDialog(row?: any) {
  rankForm.value = row
    ? {
        isEdit: true,
        rankCode: row.rankCode,
        rankName: row.rankName,
        minReceivedSales: Number(row.minReceivedSales ?? 0),
        maxActiveClaims: Number(row.maxActiveClaims ?? 30)
      }
    : { isEdit: false, rankCode: '', rankName: '', minReceivedSales: 500000, maxActiveClaims: 30 }
  rankDialog.value = true
}

async function saveRank() {
  try {
    await api.post('/admin/incentives/ranks', {
      rankCode: rankForm.value.rankCode,
      rankName: rankForm.value.rankName,
      minReceivedSales: rankForm.value.minReceivedSales,
      maxActiveClaims: rankForm.value.maxActiveClaims
    })
    ElMessage.success('渠道伙伴级别配置已保存')
    rankDialog.value = false
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

function openRuleDialog(row?: any) {
  if (row) {
    ruleForm.value = {
      id: row.id,
      scope: row.scope || 'RANK_CATEGORY',
      calcMode: row.calcMode || 'FIXED_RATE',
      rate: Number(row.rate ?? 0.05),
      partnerId: row.partnerId || undefined,
      rankCode: row.rankCode || undefined,
      categoryId: row.categoryId || undefined,
      productId: row.productId || undefined,
      basisType: row.basisType || 'TAX_INCLUDED',
      minMarginRate: Number(row.minMarginRate ?? 0.15),
      belowLineFactor: Number(row.belowLineFactor ?? 0.5)
    }
  } else {
    ruleForm.value = {
      id: 0,
      scope: 'RANK_CATEGORY',
      calcMode: 'FIXED_RATE',
      rate: 0.08,
      partnerId: undefined,
      rankCode: 'GOLD',
      categoryId: categories.value[0]?.id || 1,
      productId: undefined,
      basisType: 'TAX_INCLUDED',
      minMarginRate: 0.15,
      belowLineFactor: 0.5
    }
  }
  ruleDialog.value = true
}

async function saveRule() {
  const payload = {
    scope: ruleForm.value.scope,
    calcMode: ruleForm.value.calcMode,
    rate: ruleForm.value.rate,
    basisType: ruleForm.value.basisType,
    partnerId: ruleForm.value.scope.startsWith('PARTNER_') ? (ruleForm.value.partnerId || null) : null,
    rankCode: ruleForm.value.scope.startsWith('RANK_') ? (ruleForm.value.rankCode || null) : null,
    categoryId: ruleForm.value.scope.includes('CATEGORY') ? (ruleForm.value.categoryId || null) : null,
    productId: ruleForm.value.scope.endsWith('_PRODUCT') ? (ruleForm.value.productId || null) : null,
    minMarginRate: ruleForm.value.calcMode === 'GROSS_PROFIT_RATE' ? ruleForm.value.minMarginRate : 0,
    belowLineFactor: ruleForm.value.calcMode === 'GROSS_PROFIT_RATE' ? ruleForm.value.belowLineFactor : 1
  }
  try {
    if (ruleForm.value.id) {
      await api.put(`/admin/rules/${ruleForm.value.id}`, payload)
      ElMessage.success('佣金规则已更新')
    } else {
      await api.post('/admin/rules', payload)
      ElMessage.success('自定义佣金规则草稿已创建，点击「发布」即可生效')
    }
    ruleDialog.value = false
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function publishRule(id: number) {
  try {
    await api.post(`/admin/rules/${id}/publish`)
    ElMessage.success('规则已发布生效')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function retireRule(id: number) {
  try {
    await api.post(`/admin/rules/${id}/retire`)
    ElMessage.success('规则已停用归档')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function createOrder() {
  try {
    await api.post('/admin/orders', {
      customerId: orderForm.value.customerId,
      projectName: orderForm.value.projectName,
      items: [{ productId: orderForm.value.productId, quantity: orderForm.value.quantity }]
    })
    ElMessage.success('草稿订单已创建')
    orderDialog.value = false
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function confirmOrder(id: number) {
  try {
    await api.post(`/admin/orders/${id}/confirm`)
    ElMessage.success('订单已确认并锁定佣金快照')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

function openReceiptDialog(orderId: number) {
  receiptForm.value = { orderId, amount: 10000, externalRef: 'BANK-' + Date.now() }
  receiptDialog.value = true
}

async function createReceipt() {
  try {
    await api.post('/admin/receipts', receiptForm.value)
    ElMessage.success('回款单已录入')
    receiptDialog.value = false
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function confirmReceipt(id: number) {
  try {
    await api.post(`/admin/receipts/${id}/confirm`)
    ElMessage.success('回款已确认并触发佣金计提')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function previewSettlement() {
  try {
    await api.post('/admin/settlements/preview', {})
    ElMessage.success('结算预览批次已生成')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function approveSettlement(id: number) {
  try {
    await api.post(`/admin/settlements/${id}/approve`)
    ElMessage.success('结算批次已确认并释放可提现余额')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function approveWithdrawal(id: number) {
  try {
    await api.post(`/admin/withdrawals/${id}/approve`, { reason: '审核通过' })
    ElMessage.success('提现已审批通过')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function rejectWithdrawal(id: number) {
  const { value } = await ElMessageBox.prompt('请输入拒绝原因', '拒绝提现').catch(() => ({ value: '' }))
  if (!value) return
  try {
    await api.post(`/admin/withdrawals/${id}/reject`, { reason: value })
    ElMessage.success('提现已拒绝并解冻余额')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

async function recordPaymentPrompt(row: any) {
  const { value } = await ElMessageBox.prompt('请输入银行转账流水号', '登记线下付款').catch(() => ({ value: '' }))
  if (!value) return
  try {
    await api.post(`/admin/withdrawals/${row.id}/record-payment`, {
      transactionNo: value,
      actualAmount: row.requestedAmount,
      deductionAmount: 0
    })
    ElMessage.success('已登记付款凭证')
    await refreshCurrent()
  } catch (e: any) { ElMessage.error(e.message) }
}

onMounted(() => {
  if (token.value) refreshCurrent()
})
</script>

<style scoped>
.login-wrap {
  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 28px clamp(24px, 5vw, 72px) 22px;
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
  color: #bae6fd;
  background: rgba(22, 104, 255, 0.2);
  border: 1px solid rgba(96, 165, 250, 0.35);
  backdrop-filter: blur(8px);
}
.login-stage {
  position: relative;
  z-index: 2;
  width: 100%;
  max-width: 1240px;
  margin: auto;
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(340px, 440px);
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
  font-size: clamp(34px, 4.4vw, 56px);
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
  font-size: clamp(15px, 1.45vw, 20px);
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
.login-foot {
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
.admin-shell {
  display: flex;
  min-height: 100vh;
  gap: 18px;
  padding: 18px;
}
.sidebar {
  width: 230px;
  flex-shrink: 0;
  padding: 20px 14px;
  display: flex;
  flex-direction: column;
}
.side-brand {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 4px 6px 16px;
  border-bottom: 1px solid rgba(0, 47, 167, 0.1);
}
.side-logo {
  height: 42px;
  max-width: 100%;
  width: auto;
  object-fit: contain;
}
.side-title {
  font-weight: 800;
  color: #002fa7;
  font-size: 16px;
}
.side-sub {
  font-size: 12px;
  color: #64748b;
}
.nav-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 16px;
  flex: 1;
}
.nav-item {
  text-align: left;
  padding: 11px 14px;
  border-radius: 12px;
  border: none;
  background: transparent;
  color: #1e293b;
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s;
}
.nav-item:hover {
  background: rgba(0, 47, 167, 0.08);
  color: #002fa7;
}
.nav-item.active {
  background: linear-gradient(135deg, #002fa7, #1d4ed8);
  color: #fff;
  box-shadow: 0 8px 20px rgba(0, 47, 167, 0.24);
}
.side-user {
  margin-top: 16px;
  padding: 12px;
  border-radius: 12px;
  background: rgba(0, 47, 167, 0.05);
}
.user-name {
  font-weight: 700;
  font-size: 14px;
  color: #001d6c;
}
.user-role {
  font-size: 12px;
  color: #64748b;
  margin-top: 2px;
}
.main-area {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.top-bar {
  padding: 16px 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.page-title {
  margin: 0;
  font-size: 20px;
  color: #001d6c;
}
.page-hint {
  font-size: 12px;
  color: #64748b;
}
.section-grid {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 14px;
}
.kpi-card {
  padding: 20px;
  animation: kpiEnter 0.52s cubic-bezier(0.22, 1, 0.36, 1) both;
}
.kpi-card:nth-child(1) { animation-delay: 0.02s; }
.kpi-card:nth-child(2) { animation-delay: 0.08s; }
.kpi-card:nth-child(3) { animation-delay: 0.14s; }
.kpi-card:nth-child(4) { animation-delay: 0.2s; }
@keyframes kpiEnter {
  from {
    opacity: 0;
    transform: translateY(14px) scale(0.985);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}
.kpi-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.kpi-label {
  font-size: 13px;
  opacity: 0.85;
}
.kpi-badge-light {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.2);
  color: #ffffff;
}
.kpi-badge-blue {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(0, 47, 167, 0.08);
  color: #002fa7;
}
.kpi-badge-green {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(8, 207, 142, 0.14);
  color: #059669;
}
.kpi-value {
  font-size: 26px;
  margin: 8px 0;
}
.kpi-sub {
  font-size: 12px;
  opacity: 0.8;
}
.text-klein {
  color: #002fa7;
}
.two-col {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 16px;
}
.panel-box {
  padding: 20px;
}
.box-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}
.box-title {
  margin: 0 0 14px;
  font-size: 16px;
  color: #001d6c;
}
.box-head .box-title {
  margin-bottom: 0;
}
.todo-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.todo-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.65);
  border: 1px solid rgba(0, 47, 167, 0.1);
  cursor: pointer;
}
.todo-item:hover {
  background: rgba(0, 47, 167, 0.06);
}
.hint-line {
  margin-top: 12px;
  font-size: 13px;
  color: #475569;
}
.partner-link-btn {
  border: none;
  background: transparent;
  padding: 0;
  color: #002fa7;
  font-weight: 600;
  font-size: 13px;
  cursor: pointer;
  text-align: left;
  text-decoration: underline;
  text-underline-offset: 3px;
}
.partner-link-btn:hover {
  color: #1d4ed8;
}
.detail-stack {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.detail-card {
  padding: 16px 18px;
  border-radius: 14px;
  background: linear-gradient(145deg, rgba(0, 47, 167, 0.05), rgba(56, 189, 248, 0.06));
  border: 1px solid rgba(0, 47, 167, 0.14);
}
.detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}
.detail-name {
  font-size: 17px;
  color: #001d6c;
}
.detail-meta-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 16px;
  font-size: 13px;
  color: #475569;
}
.detail-meta-grid b {
  color: #0f172a;
  font-weight: 600;
}
.bal-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}
.bal-box {
  padding: 12px 14px;
  border-radius: 12px;
  background: #f8fafc;
  border: 1px solid rgba(0, 47, 167, 0.12);
}
.bal-primary {
  background: linear-gradient(135deg, #002fa7, #1d4ed8);
  color: #ffffff;
  border-color: transparent;
}
.bal-label {
  font-size: 12px;
  opacity: 0.82;
}
.bal-val {
  font-size: 18px;
  font-weight: 700;
  margin-top: 4px;
}
.sub-sec-title {
  font-size: 13px;
  font-weight: 700;
  color: #001d6c;
  margin: 4px 0 8px;
}
@media (max-width: 960px) {
  .admin-shell { flex-direction: column; padding: 10px; }
  .sidebar { width: 100%; }
  .nav-list { flex-direction: row; flex-wrap: wrap; }
  .two-col { grid-template-columns: 1fr; }
  .bal-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>

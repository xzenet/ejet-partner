<template>
  <div class="help-root">
    <!-- 1. Embedded HD Tutorial Video Showcase -->
    <div class="glass-panel panel-box">
      <div class="help-head">
        <div>
          <h3 class="help-title">平台教学演示视频（全流程 6 幕精讲）</h3>
          <p class="help-sub">点击下方章节标签可一键跳转对应操作画面 · 覆盖经营工作台、报备防撞单、8 级佣金规则与审付分离</p>
        </div>
        <a :href="videoUrl" download="EJET_易捷渠道管理平台教学演示.mp4" class="dl-btn">下载教学视频 (MP4)</a>
      </div>

      <div class="video-shell">
        <video
          ref="videoRef"
          :src="videoUrl"
          controls
          playsinline
          preload="metadata"
          class="tutorial-video"
        >
          您的浏览器不支持 HTML5 视频播放，请点击右上角下载观看。
        </video>
      </div>

      <div class="chapter-pills">
        <button
          v-for="(ch, idx) in chapters"
          :key="ch.title"
          :class="['ch-pill', { active: activeChapter === idx }]"
          @click="seekChapter(idx, ch.sec)"
        >
          <span class="ch-time">{{ ch.time }}</span>
          <span>{{ ch.title }}</span>
        </button>
      </div>
    </div>

    <!-- 2. Quickstart 6-Step Operational Flow -->
    <div class="glass-panel panel-box">
      <h3 class="help-title">快速上手 6 步闭环指南</h3>
      <div class="steps-grid">
        <div v-for="(s, i) in steps" :key="s.title" class="step-card">
          <div class="step-num">0{{ i + 1 }}</div>
          <div class="step-body">
            <div class="step-name">{{ s.title }}</div>
            <div class="step-desc">{{ s.desc }}</div>
          </div>
        </div>
      </div>
    </div>

    <!-- 3. 8-Level Commission Engine & Roles -->
    <div class="help-two-col">
      <div class="glass-panel panel-box">
        <h3 class="help-title">8 级自定义佣金规则优先级速查</h3>
        <div class="rule-list">
          <div v-for="r in ruleLevels" :key="r.rank" class="rule-row">
            <span class="rule-badge">P{{ r.rank }}</span>
            <div class="rule-info">
              <b>{{ r.name }}</b>
              <div class="rule-desc">{{ r.desc }}</div>
            </div>
          </div>
        </div>
      </div>

      <div class="glass-panel panel-box">
        <h3 class="help-title">角色权限矩阵与生产运维命令</h3>
        <div class="role-list">
          <div v-for="ro in roles" :key="ro.name" class="role-row">
            <span class="role-tag">{{ ro.name }}</span>
            <span class="role-desc">{{ ro.scope }}</span>
          </div>
        </div>
        <div class="ops-box">
          <div class="ops-title">生产环境一键部署与每日备份</div>
          <pre class="ops-code">bash deploy/scripts/install.sh   # 一键生成密钥并启动全栈容器
bash deploy/scripts/backup.sh    # 每日定时备份 MySQL 数据库</pre>
          <div class="ops-foot">
            开源协议：GNU AGPL-3.0 ｜ 技术支持与二次开发联系：<b>QQ 26881858</b>
          </div>
        </div>
      </div>
    </div>

    <!-- 4. FAQ Accordion -->
    <div class="glass-panel panel-box">
      <h3 class="help-title">常见问题解答（FAQ）</h3>
      <el-collapse v-model="openFaqs">
        <el-collapse-item v-for="f in faqs" :key="f.id" :title="f.q" :name="f.id">
          <div class="faq-ans">{{ f.a }}</div>
        </el-collapse-item>
      </el-collapse>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

const videoUrl = `${import.meta.env.BASE_URL}tutorial-demo.mp4`
const videoRef = ref<HTMLVideoElement | null>(null)
const activeChapter = ref(0)
const openFaqs = ref(['1'])

const chapters = [
  { time: '00:00', sec: 0, title: '01 开篇总览' },
  { time: '00:08', sec: 8, title: '02 管理端驾驶舱' },
  { time: '00:18', sec: 17.5, title: '03 报备防撞单' },
  { time: '00:28', sec: 27, title: '04 8 级佣金规则' },
  { time: '00:38', sec: 36.5, title: '05 回款与审付分离' },
  { time: '00:48', sec: 46, title: '06 伙伴全景工作台' }
]

function seekChapter(idx: number, sec: number) {
  activeChapter.value = idx
  if (videoRef.value) {
    videoRef.value.currentTime = sec
    videoRef.value.play().catch(() => {})
  }
}

const steps = [
  { title: '首次登录与修改密码', desc: '使用初始管理员账号登录后，立即点击顶部「修改密码」更新强密码。' },
  { title: '建档伙伴与配规则', desc: '在「渠道伙伴」新建伙伴并设置职级；在「佣金规则」自定义产品类别与职级费率。' },
  { title: '审批客户报备防撞单', desc: '核验伙伴提交的项目名称、预算与加密联系方式，通过后进入 30 天线索保护期。' },
  { title: '确认订单锁定佣金快照', desc: '创建并确认销售订单，系统自动按最高优先级命中佣金费率并永久锁定快照。' },
  { title: '登记回款与月度结算', desc: '财务登记客户回款按比例释放佣金，经月度结算审批后自动转入伙伴可提现余额。' },
  { title: '审付分离打款与对账', desc: '财务审核提现申请、出纳登记打款流水号，每日一键执行复式账本核对与 CSV 导出。' }
]

const ruleLevels = [
  { rank: 1, name: '单笔订单特批', desc: '针对重大战略项目单独批复的专属佣金比例（最高优先）' },
  { rank: 2, name: '指定伙伴 + 指定产品', desc: '特定核心伙伴销售某款主推产品的专属协议费率' },
  { rank: 3, name: '指定伙伴 + 产品类别', desc: '特定伙伴在某个产品大类（如系统集成）的协议费率' },
  { rank: 4, name: '伙伴职级 + 指定产品', desc: '如「金牌伙伴（200万+）+ AI 算力服务器」专属激励费率' },
  { rank: 5, name: '伙伴职级 + 产品类别', desc: '如「银牌伙伴（100万+）+ 软件类」阶梯激励费率' },
  { rank: 6, name: '指定产品默认规则', desc: '单款产品对所有渠道伙伴统一生效的基准费率' },
  { rank: 7, name: '产品类别默认规则', desc: '电脑硬件 / 服务器 / 软件 / 系统集成 / 广告及自定义类别默认费率' },
  { rank: 8, name: '伙伴职级默认规则', desc: '普通（默认）/ 铜牌（50万+）/ 银牌（100万+）/ 金牌（200万+）兜底费率' }
]

const roles = [
  { name: '系统管理员', scope: '全局配置、渠道建档、佣金规则、客户审批、全部业务管理' },
  { name: '公司销售', scope: '协助跟进报备客户、推进商机保护期、录入销售订单' },
  { name: '财务审核', scope: '回款确认、月度结算审批、提现初审与复核（不可自付）' },
  { name: '财务出纳', scope: '对审核通过的提现单执行线下银行打款并录入流水回执' },
  { name: '只读审计', scope: '查阅复式账本、每日对账与全链路操作审计日志' }
]

const faqs = [
  {
    id: '1',
    q: '修改佣金规则后，会影响之前已经确认的历史订单吗？',
    a: '不会。订单在点击「确认」的瞬间，系统就会将命中的规则版本与比例写入不可变佣金快照，后续调整规则仅对新确认的订单生效，避免事后扯皮。'
  },
  {
    id: '2',
    q: '为什么客户回款后，伙伴端余额先进入「待结算佣金」而不是直接「可提现」？',
    a: '为了配合企业财务月结与售后退换货风控，回款释放的佣金先进入「待结算佣金」；财务在「结算与提现」页面发起月度结算并审批通过后，资金自动划转至「可提现余额」。'
  },
  {
    id: '3',
    q: '如何避免业务员之间抢单或撞单？',
    a: '伙伴提交报备时需填写单位名称、项目名称、预算及联系人电话（AES 加密存库）。系统自动执行名称与联系方式防撞单查重，审批通过后客户依次进入线索保护期（30天）→ 商机保护期（90天）→ 成交长期绑定。'
  },
  {
    id: '4',
    q: '提现「审付分离」是如何保障资金安全的？',
    a: '审核提现申请与执行出纳打款拆分给两个独立权限角色，防止单人既审核又付款；同时提现提交即冻结对应可提现余额，防止重复提现或超额提现。'
  }
]
</script>

<style scoped>
.help-root {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.help-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.help-title {
  margin: 0 0 6px;
  font-size: 16px;
  font-weight: 800;
  color: #001d6c;
}
.help-sub {
  margin: 0;
  font-size: 13px;
  color: #64748b;
}
.dl-btn {
  display: inline-flex;
  align-items: center;
  padding: 7px 16px;
  border-radius: 999px;
  background: linear-gradient(135deg, #002fa7, #1d4ed8);
  color: #ffffff;
  font-size: 13px;
  font-weight: 600;
  text-decoration: none;
  box-shadow: 0 6px 16px rgba(0, 47, 167, 0.22);
}
.video-shell {
  width: 100%;
  border-radius: 14px;
  overflow: hidden;
  background: #040d26;
  border: 1px solid rgba(0, 47, 167, 0.18);
  box-shadow: 0 12px 32px rgba(2, 12, 42, 0.18);
}
.tutorial-video {
  width: 100%;
  max-height: 520px;
  display: block;
  background: #040d26;
}
.chapter-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}
.ch-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 13px;
  border-radius: 999px;
  border: 1px solid rgba(0, 47, 167, 0.2);
  background: rgba(255, 255, 255, 0.8);
  color: #1e293b;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s;
}
.ch-pill:hover,
.ch-pill.active {
  background: #002fa7;
  color: #ffffff;
  border-color: #002fa7;
}
.ch-time {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 11px;
  opacity: 0.85;
}
.steps-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-top: 12px;
}
.step-card {
  display: flex;
  gap: 12px;
  padding: 14px;
  border-radius: 12px;
  background: rgba(240, 246, 255, 0.7);
  border: 1px solid rgba(0, 47, 167, 0.1);
}
.step-num {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: linear-gradient(135deg, #002fa7, #08cf8e);
  color: #ffffff;
  font-weight: 800;
  font-size: 13px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.step-name {
  font-size: 14px;
  font-weight: 700;
  color: #001d6c;
  margin-bottom: 4px;
}
.step-desc {
  font-size: 12px;
  color: #475569;
  line-height: 1.55;
}
.help-two-col {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}
.rule-list, .role-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 10px;
}
.rule-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.65);
  border: 1px solid rgba(0, 47, 167, 0.08);
  font-size: 13px;
}
.rule-badge {
  padding: 2px 7px;
  border-radius: 6px;
  background: #002fa7;
  color: #ffffff;
  font-size: 11px;
  font-weight: 700;
  flex-shrink: 0;
}
.rule-desc {
  font-size: 12px;
  color: #64748b;
  margin-top: 2px;
}
.role-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.65);
  border: 1px solid rgba(0, 47, 167, 0.08);
  font-size: 13px;
}
.role-tag {
  padding: 3px 10px;
  border-radius: 6px;
  background: rgba(8, 207, 142, 0.14);
  color: #047857;
  font-weight: 700;
  font-size: 12px;
  white-space: nowrap;
}
.role-desc {
  color: #475569;
  font-size: 12px;
}
.ops-box {
  margin-top: 14px;
  padding: 12px 14px;
  border-radius: 12px;
  background: #0b1b42;
  color: #e2e8f0;
}
.ops-title {
  font-size: 13px;
  font-weight: 700;
  color: #7dd3fc;
  margin-bottom: 6px;
}
.ops-code {
  margin: 0;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  line-height: 1.6;
  color: #a7f3d0;
  white-space: pre-wrap;
}
.ops-foot {
  margin-top: 8px;
  font-size: 12px;
  color: #cbd5e1;
}
.faq-ans {
  font-size: 13px;
  color: #475569;
  line-height: 1.65;
}
@media (max-width: 1024px) {
  .steps-grid { grid-template-columns: 1fr; }
  .help-two-col { grid-template-columns: 1fr; }
}
</style>

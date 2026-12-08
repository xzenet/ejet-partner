<template>
  <div class="phelp-root">
    <!-- 1. Embedded HD Tutorial Video -->
    <div class="glass-card card-pad">
      <div class="ph-head">
        <div>
          <div class="section-title" style="margin-bottom:4px;">渠道伙伴教学演示视频（6 幕快速上手）</div>
          <div class="ic-meta">点击下方章节按钮可一键跳至对应功能讲解</div>
        </div>
        <a :href="videoUrl" download="EJET_易捷渠道管理平台教学演示.mp4" class="ph-dl">下载视频</a>
      </div>

      <div class="ph-video-box">
        <video
          ref="videoRef"
          :src="videoUrl"
          controls
          playsinline
          preload="metadata"
          class="ph-video"
        >
          您的浏览器不支持视频播放。
        </video>
      </div>

      <div class="ph-chapters">
        <button
          v-for="(ch, idx) in chapters"
          :key="ch.title"
          :class="['ph-ch-btn', { active: activeChapter === idx }]"
          @click="seekChapter(idx, ch.sec)"
        >
          <span>{{ ch.time }}</span>
          <span>{{ ch.title }}</span>
        </button>
      </div>
    </div>

    <!-- 2. Partner 5-Step Quickstart -->
    <div class="glass-card card-pad">
      <div class="section-title">伙伴 5 步快速上手指南</div>
      <div class="ph-steps">
        <div v-for="(s, i) in steps" :key="s.title" class="ph-step">
          <div class="ph-num">{{ i + 1 }}</div>
          <div>
            <div class="ph-st">{{ s.title }}</div>
            <div class="ic-meta">{{ s.desc }}</div>
          </div>
        </div>
      </div>
    </div>

    <!-- 3. Partner Rank & Protection Quick Reference -->
    <div class="glass-card card-pad">
      <div class="section-title">伙伴职级晋升与客户保护期说明</div>
      <div class="ph-grid-2">
        <div class="info-card">
          <strong>4 大伙伴职级门槛</strong>
          <div class="ic-meta">• 普通伙伴（默认）：新入驻起步，享受标准基础佣金</div>
          <div class="ic-meta">• 铜牌伙伴（累计回款 50 万+）：解锁铜牌专属加点费率</div>
          <div class="ic-meta">• 银牌伙伴（累计回款 100 万+）：更高报备额度与银牌费率</div>
          <div class="ic-meta">• 金牌伙伴（累计回款 200 万+）：最高荣誉职级与金牌费率</div>
        </div>
        <div class="info-card">
          <strong>客户防撞单三阶段保护</strong>
          <div class="ic-meta">• 线索保护期（30 天）：报备审批通过即锁定归属，防他人抢报</div>
          <div class="ic-meta">• 商机保护期（90 天）：推进需求后由公司升级保护，支持申请续期</div>
          <div class="ic-meta">• 成交长期绑定：客户签约回款后长期归属，续购持续享佣</div>
        </div>
      </div>
    </div>

    <!-- 4. Partner FAQ -->
    <div class="glass-card card-pad">
      <div class="section-title">常见问题 FAQ</div>
      <div v-for="f in faqs" :key="f.q" class="info-card">
        <strong>{{ f.q }}</strong>
        <div class="ic-meta" style="margin-top:6px;line-height:1.6;">{{ f.a }}</div>
      </div>
      <div class="ic-meta" style="text-align:center;margin-top:10px;">
        © EJET 易捷渠道销售管理平台 · 如需协助请联系渠道运营或技术支持 QQ: <b>26881858</b>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

const videoUrl = `${import.meta.env.BASE_URL}tutorial-demo.mp4`
const videoRef = ref<HTMLVideoElement | null>(null)
const activeChapter = ref(0)

const chapters = [
  { time: '00:00', sec: 0, title: '平台总览' },
  { time: '00:08', sec: 8, title: '管理端驾驶舱' },
  { time: '00:18', sec: 17.5, title: '客户报备' },
  { time: '00:28', sec: 27, title: '佣金规则' },
  { time: '00:38', sec: 36.5, title: '回款结算' },
  { time: '00:48', sec: 46, title: '伙伴工作台' }
]

function seekChapter(idx: number, sec: number) {
  activeChapter.value = idx
  if (videoRef.value) {
    videoRef.value.currentTime = sec
    videoRef.value.play().catch(() => {})
  }
}

const steps = [
  { title: '首次登录修改密码并绑定收款卡', desc: '进入【个人中心】修改初始登录密码，并提交本人或企业对公收款银行卡等待财务实名核验。' },
  { title: '提交客户报备（防撞单）', desc: '在【客户与报备】完整填写单位名称、项目名称、产品类别、预算与联系人电话，提交后系统自动防撞单。' },
  { title: '跟进订单与佣金穿透', desc: '客户签约后可在【销售订单】或【工作台】点击「穿透」查看每笔订单锁定费率与回款释放记录。' },
  { title: '随时核对 6 项资金余额', desc: '在【工作台】与【收益与提现】一眼查看可提现、待结算、提现冻结、累计已发放、退款待抵扣与累计扣减。' },
  { title: '开放窗口发起提现与导出对账单', desc: '每月 5–10 日提现窗口期选择已核验收款卡发起提现，支持一键导出 UTF-8 对账单 CSV。' }
]

const faqs = [
  {
    q: 'Q1：为什么「待结算佣金」还不能直接提现？',
    a: '客户回款后佣金先按比例释放到「待结算佣金」，经财务月度结算审批通过后自动转入「可提现余额」，即可在提现开放窗口申请提现。'
  },
  {
    q: 'Q2：客户保护期快到期了怎么办？',
    a: '在【客户与报备】名下归属客户列表中，针对处于保护期内的客户点击「申请续期保护」，即可延长 30 天跟进保护期。'
  },
  {
    q: 'Q3：提交提现申请后想取消怎么操作？',
    a: '在财务尚未审核通过前，可在【收益与提现】→「提现记录」中点击「撤回申请」，冻结余额会立即退回至可提现余额。'
  }
]
</script>

<style scoped>
.phelp-root {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.ph-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}
.ph-dl {
  padding: 5px 12px;
  border-radius: 999px;
  background: #002fa7;
  color: #ffffff;
  font-size: 12px;
  font-weight: 600;
  text-decoration: none;
}
.ph-video-box {
  border-radius: 12px;
  overflow: hidden;
  background: #040d26;
  border: 1px solid rgba(0, 47, 167, 0.16);
}
.ph-video {
  width: 100%;
  max-height: 440px;
  display: block;
  background: #040d26;
}
.ph-chapters {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 10px;
}
.ph-ch-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 11px;
  border-radius: 999px;
  border: 1px solid rgba(0, 47, 167, 0.2);
  background: rgba(255, 255, 255, 0.85);
  color: #1e293b;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.ph-ch-btn.active,
.ph-ch-btn:hover {
  background: #002fa7;
  color: #ffffff;
  border-color: #002fa7;
}
.ph-steps {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.ph-step {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  padding: 10px 12px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid rgba(0, 47, 167, 0.1);
}
.ph-num {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  background: linear-gradient(135deg, #002fa7, #08cf8e);
  color: #ffffff;
  font-size: 12px;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.ph-st {
  font-size: 13px;
  font-weight: 700;
  color: #001d6c;
}
.ph-grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}
@media (max-width: 767px) {
  .ph-grid-2 { grid-template-columns: 1fr; }
}
</style>

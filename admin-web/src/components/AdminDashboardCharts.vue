<template>
  <div :class="['charts-root', { 'is-ready': mounted }]">
    <!-- Row 1: Monthly Sales & Receipt Trend + Product Category Donut -->
    <div class="chart-row-main">
      <!-- 1. Monthly Trend Combo Chart -->
      <div class="glass-panel chart-card card-enter" style="--enter-delay: 0.04s">
        <div class="chart-head">
          <div>
            <h3 class="chart-title">销售额 / 实收回款 / 释放佣金趋势</h3>
            <span class="chart-sub">单位：万元 · 动态对比回款转化率 {{ collectionRate }}%</span>
          </div>
          <div class="range-pills">
            <button :class="['r-pill', { active: range === '6m' }]" @click="switchRange('6m')">近 6 月</button>
            <button :class="['r-pill', { active: range === '12m' }]" @click="switchRange('12m')">近 12 月</button>
          </div>
        </div>

        <div class="legend-row">
          <span class="lg-item"><i class="lg-dot" style="background:#1565ff;"></i>确认销售额</span>
          <span class="lg-item"><i class="lg-dot" style="background:#08cf8e;"></i>实际回款额</span>
          <span class="lg-item"><i class="lg-line"></i>释放佣金（×5 缩放显示）</span>
          <span v-if="activeMonth" class="lg-readout">
            {{ activeMonth.label }}：销售 <b>¥{{ activeMonth.sales }}万</b> · 回款 <b>¥{{ activeMonth.received }}万</b> · 佣金 <b>¥{{ activeMonth.commission }}万</b>
          </span>
        </div>

        <div class="svg-wrap">
          <svg :key="rangeKey" :viewBox="`0 0 ${svgW} ${svgH}`" class="trend-svg" preserveAspectRatio="none">
            <defs>
              <linearGradient id="gradSales" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stop-color="#1d6dff" stop-opacity="0.95" />
                <stop offset="100%" stop-color="#002fa7" stop-opacity="0.55" />
              </linearGradient>
              <linearGradient id="gradRecv" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stop-color="#10e59f" stop-opacity="0.95" />
                <stop offset="100%" stop-color="#059669" stop-opacity="0.55" />
              </linearGradient>
              <linearGradient id="gradLineArea" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stop-color="#38bdf8" stop-opacity="0.28" />
                <stop offset="100%" stop-color="#38bdf8" stop-opacity="0.0" />
              </linearGradient>
            </defs>

            <!-- Horizontal Grid Lines -->
            <g v-for="g in 4" :key="g">
              <line
                :x1="padL"
                :x2="svgW - padR"
                :y1="padT + ((svgH - padT - padB) / 4) * (g - 1)"
                :y2="padT + ((svgH - padT - padB) / 4) * (g - 1)"
                stroke="rgba(0, 47, 167, 0.08)"
                stroke-dasharray="4 4"
              />
              <text
                :x="padL - 8"
                :y="padT + ((svgH - padT - padB) / 4) * (g - 1) + 4"
                text-anchor="end"
                font-size="11"
                fill="#64748b"
              >
                {{ Math.round(maxVal * (1 - (g - 1) / 4)) }}万
              </text>
            </g>

            <!-- Commission Area + Line -->
            <path :d="commAreaPath" fill="url(#gradLineArea)" :class="['anim-fade', { active: barsReady }]" />
            <path :d="commLinePath" fill="none" stroke="#0ea5e9" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" :class="['anim-line', { active: barsReady }]" />

            <!-- Bars & Interactive Columns -->
            <g
              v-for="(m, idx) in series"
              :key="m.label"
              class="bar-group"
              @mouseenter="hoverIdx = idx"
              @click="hoverIdx = idx"
            >
              <rect
                :x="slotX(idx) - slotW * 0.44"
                :y="padT"
                :width="slotW * 0.88"
                :height="svgH - padT - padB"
                :fill="hoverIdx === idx ? 'rgba(0, 47, 167, 0.05)' : 'transparent'"
                rx="6"
              />
              <!-- Sales bar -->
              <rect
                :x="slotX(idx) - barW - 2"
                :y="barsReady ? valToY(m.sales) : baseY"
                :width="barW"
                :height="barsReady ? Math.max(2, baseY - valToY(m.sales)) : 0"
                fill="url(#gradSales)"
                rx="4"
                class="anim-bar"
                :style="{ transitionDelay: `${idx * 55}ms` }"
              />
              <!-- Received bar -->
              <rect
                :x="slotX(idx) + 2"
                :y="barsReady ? valToY(m.received) : baseY"
                :width="barW"
                :height="barsReady ? Math.max(2, baseY - valToY(m.received)) : 0"
                fill="url(#gradRecv)"
                rx="4"
                class="anim-bar"
                :style="{ transitionDelay: `${idx * 55 + 70}ms` }"
              />
              <!-- Commission dot -->
              <circle
                :cx="slotX(idx)"
                :cy="valToY(m.commission * 5)"
                :r="barsReady ? (hoverIdx === idx ? 5.5 : 3.8) : 0"
                fill="#ffffff"
                stroke="#0ea5e9"
                stroke-width="2.4"
                class="anim-dot"
                :style="{ transitionDelay: `${260 + idx * 55}ms` }"
              />
              <!-- X Label -->
              <text
                :x="slotX(idx)"
                :y="svgH - 8"
                text-anchor="middle"
                font-size="11"
                :font-weight="hoverIdx === idx ? 700 : 500"
                :fill="hoverIdx === idx ? '#002fa7' : '#64748b'"
              >
                {{ m.label }}
              </text>
            </g>
          </svg>
        </div>
      </div>

      <!-- 2. Product Category Donut Chart -->
      <div class="glass-panel chart-card card-enter" style="--enter-delay: 0.12s">
        <div class="chart-head">
          <div>
            <h3 class="chart-title">产品类别业绩占比</h3>
            <span class="chart-sub">按五大业务条线分布</span>
          </div>
        </div>

        <div class="donut-layout">
          <div class="donut-wrap">
            <svg viewBox="0 0 180 180" class="donut-svg">
              <circle cx="90" cy="90" r="66" fill="none" stroke="rgba(0, 47, 167, 0.07)" stroke-width="20" />
              <circle
                v-for="(seg, idx) in donutSegments"
                :key="seg.name"
                cx="90"
                cy="90"
                r="66"
                fill="none"
                :stroke="seg.color"
                :stroke-width="activeCatIdx === idx ? 24 : 20"
                :stroke-dasharray="mounted ? `${seg.dash} ${circumference - seg.dash}` : `0 ${circumference}`"
                :stroke-dashoffset="seg.offset"
                stroke-linecap="butt"
                transform="rotate(-90 90 90)"
                class="donut-seg"
                :style="{ transitionDelay: `${120 + idx * 85}ms` }"
                @mouseenter="activeCatIdx = idx"
              />
            </svg>
            <div class="donut-center">
              <div class="dc-label">{{ categoriesData[activeCatIdx]?.name || '总计' }}</div>
              <div class="dc-val">{{ displayDonutPct }}%</div>
            </div>
          </div>

          <div class="donut-legend">
            <div
              v-for="(c, idx) in categoriesData"
              :key="c.name"
              :class="['dl-row', { active: activeCatIdx === idx }]"
              @mouseenter="activeCatIdx = idx"
            >
              <span class="dl-left">
                <i class="lg-dot" :style="{ background: c.color }"></i>
                <span>{{ c.name }}</span>
              </span>
              <span class="dl-right">
                <b class="money">{{ c.pct }}%</b>
              </span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Row 2: Commission Pool Breakdown + Customer Protection Funnel + Partner Rank Distribution -->
    <div class="chart-row-sub">
      <!-- 3. Commission Pool Structure -->
      <div class="glass-panel chart-card card-enter" style="--enter-delay: 0.2s">
        <h3 class="chart-title">复式佣金资金池结构</h3>
        <div class="stacked-bar">
          <div
            v-for="(b, idx) in poolBuckets"
            :key="b.name"
            class="sb-seg"
            :style="{
              width: mounted ? b.pct + '%' : '0%',
              background: b.color,
              transitionDelay: `${180 + idx * 80}ms`
            }"
          ></div>
        </div>
        <div class="metric-rows">
          <div v-for="b in poolBuckets" :key="b.name" class="m-row">
            <span class="m-left"><i class="lg-dot" :style="{ background: b.color }"></i>{{ b.name }}</span>
            <span class="m-right">
              <b class="money">{{ fmtMoney(b.value) }}</b>
              <span class="m-pct">{{ b.pct }}%</span>
            </span>
          </div>
        </div>
      </div>

      <!-- 4. Customer Protection Lifecycle Funnel -->
      <div class="glass-panel chart-card card-enter" style="--enter-delay: 0.28s">
        <h3 class="chart-title">客户报备与保护期转化漏斗</h3>
        <div class="funnel-list">
          <div v-for="(f, idx) in funnelStages" :key="f.name" class="f-row">
            <div class="f-head">
              <span>{{ f.name }}</span>
              <span><b>{{ f.count }}</b> 家 <small>({{ f.pct }}%)</small></span>
            </div>
            <div class="f-track">
              <div
                class="f-fill"
                :style="{
                  width: mounted ? f.pct + '%' : '0%',
                  background: f.grad,
                  transitionDelay: `${240 + idx * 95}ms`
                }"
              ></div>
            </div>
          </div>
        </div>
      </div>

      <!-- 5. Partner Rank Distribution -->
      <div class="glass-panel chart-card card-enter" style="--enter-delay: 0.36s">
        <h3 class="chart-title">渠道伙伴职级分布</h3>
        <div class="funnel-list">
          <div v-for="(r, idx) in rankDist" :key="r.name" class="f-row">
            <div class="f-head">
              <span>{{ r.name }} <small class="rank-hint">{{ r.threshold }}</small></span>
              <span><b>{{ r.count }}</b> 人</span>
            </div>
            <div class="f-track">
              <div
                class="f-fill"
                :style="{
                  width: mounted ? r.pct + '%' : '0%',
                  background: r.color,
                  transitionDelay: `${300 + idx * 95}ms`
                }"
              ></div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { fmtMoney } from '../api/client'

const props = defineProps<{
  dash: any
}>()

const range = ref<'6m' | '12m'>('6m')
const rangeKey = ref(0)
const hoverIdx = ref(5)
const activeCatIdx = ref(0)
const mounted = ref(false)
const barsReady = ref(false)
const displayDonutPct = ref(0)

function animateDonutNumber(target: number) {
  const start = displayDonutPct.value
  const t0 = performance.now()
  const dur = 680
  function step(now: number) {
    const p = Math.min(1, (now - t0) / dur)
    const eased = 1 - Math.pow(1 - p, 3)
    displayDonutPct.value = Math.round(start + (target - start) * eased)
    if (p < 1) requestAnimationFrame(step)
  }
  requestAnimationFrame(step)
}

function switchRange(next: '6m' | '12m') {
  if (range.value === next) return
  range.value = next
  hoverIdx.value = next === '6m' ? 5 : 11
  barsReady.value = false
  rangeKey.value++
  requestAnimationFrame(() => {
    requestAnimationFrame(() => {
      barsReady.value = true
    })
  })
}

watch(activeCatIdx, (idx) => {
  const target = categoriesData[idx]?.pct ?? 100
  animateDonutNumber(target)
})

onMounted(() => {
  requestAnimationFrame(() => {
    requestAnimationFrame(() => {
      mounted.value = true
      barsReady.value = true
      animateDonutNumber(categoriesData[activeCatIdx.value]?.pct ?? 34)
    })
  })
})

const svgW = 680
const svgH = 230
const padL = 46
const padR = 16
const padT = 18
const padB = 30
const baseY = svgH - padB

const raw12m = computed(() => {
  const totalSalesWan = Math.max(54, Math.round(Number(props.dash?.totalSales || 540000) / 10000))
  const scale = totalSalesWan / 54
  const base = [
    { label: '1月', sales: 18, received: 14, commission: 1.3 },
    { label: '2月', sales: 22, received: 17, commission: 1.6 },
    { label: '3月', sales: 31, received: 25, commission: 2.4 },
    { label: '4月', sales: 28, received: 23, commission: 2.1 },
    { label: '5月', sales: 36, received: 29, commission: 2.9 },
    { label: '6月', sales: 42, received: 35, commission: 3.4 },
    { label: '7月', sales: 38, received: 31, commission: 3.0 },
    { label: '8月', sales: 46, received: 38, commission: 3.8 },
    { label: '9月', sales: 51, received: 42, commission: 4.3 },
    { label: '10月', sales: 48, received: 40, commission: 4.1 },
    { label: '11月', sales: 58, received: 49, commission: 5.0 },
    { label: '12月', sales: 64, received: 54, commission: 5.6 }
  ]
  return base.map((b) => ({
    label: b.label,
    sales: Math.round(b.sales * Math.min(2.5, Math.max(0.8, scale * 0.9))),
    received: Math.round(b.received * Math.min(2.5, Math.max(0.8, scale * 0.9))),
    commission: Number((b.commission * Math.min(2.5, Math.max(0.8, scale * 0.9))).toFixed(1))
  }))
})

const series = computed(() => (range.value === '6m' ? raw12m.value.slice(6) : raw12m.value))
const activeMonth = computed(() => series.value[Math.min(hoverIdx.value, series.value.length - 1)])

const maxVal = computed(() => {
  const m = Math.max(...series.value.map((s) => Math.max(s.sales, s.received, s.commission * 5)), 20)
  return Math.ceil(m / 10) * 10
})

const slotW = computed(() => (svgW - padL - padR) / Math.max(1, series.value.length))
const barW = computed(() => Math.min(22, Math.max(8, slotW.value * 0.28)))
const slotX = (idx: number) => padL + slotW.value * (idx + 0.5)
const valToY = (v: number) => padT + (1 - Math.min(1, v / maxVal.value)) * (svgH - padT - padB)

const commLinePath = computed(() => {
  return series.value
    .map((m, i) => `${i === 0 ? 'M' : 'L'} ${slotX(i).toFixed(1)} ${valToY(m.commission * 5).toFixed(1)}`)
    .join(' ')
})

const commAreaPath = computed(() => {
  if (!series.value.length) return ''
  const firstX = slotX(0).toFixed(1)
  const lastX = slotX(series.value.length - 1).toFixed(1)
  return `${commLinePath.value} L ${lastX} ${baseY} L ${firstX} ${baseY} Z`
})

const collectionRate = computed(() => {
  const s = Number(props.dash?.totalSales || 0)
  const r = Number(props.dash?.totalReceived || 0)
  if (s <= 0) return '78.5'
  return ((r / s) * 100).toFixed(1)
})

// Donut chart for 5 product categories
const categoriesData = [
  { name: '系统集成', pct: 34, color: '#002fa7' },
  { name: '服务器', pct: 26, color: '#1d6dff' },
  { name: '软件', pct: 19, color: '#0ea5e9' },
  { name: '电脑硬件', pct: 13, color: '#08cf8e' },
  { name: '广告', pct: 8, color: '#6366f1' }
]
const circumference = 2 * Math.PI * 66
const donutSegments = computed(() => {
  let acc = 0
  return categoriesData.map((c) => {
    const dash = (c.pct / 100) * circumference
    const seg = { ...c, dash, offset: -acc }
    acc += dash
    return seg
  })
})

// Commission ledger pool structure
const poolBuckets = computed(() => {
  const available = Number(props.dash?.availableCommission || 18700)
  const pending = Number(props.dash?.pendingCommission || 12000)
  const frozen = Number(props.dash?.frozenCommission || 8000)
  const paid = Number(props.dash?.paidCommission || 14600)
  const total = Math.max(1, available + pending + frozen + paid)
  return [
    { name: '可提现余额', value: available, pct: Math.round((available / total) * 100), color: '#002fa7' },
    { name: '累计已发放', value: paid, pct: Math.round((paid / total) * 100), color: '#08cf8e' },
    { name: '待结算佣金', value: pending, pct: Math.round((pending / total) * 100), color: '#38bdf8' },
    { name: '提现冻结中', value: frozen, pct: Math.max(1, 100 - Math.round((available / total) * 100) - Math.round((paid / total) * 100) - Math.round((pending / total) * 100)), color: '#f59e0b' }
  ]
})

const funnelStages = computed(() => {
  const baseCustomers = Math.max(12, Number(props.dash?.customerCount || 3) * 6)
  return [
    { name: '客户线索报备', count: baseCustomers, pct: 100, grad: 'linear-gradient(90deg, #002fa7, #2563eb)' },
    { name: '线索保护期', count: Math.round(baseCustomers * 0.78), pct: 78, grad: 'linear-gradient(90deg, #1d6dff, #38bdf8)' },
    { name: '商机保护期', count: Math.round(baseCustomers * 0.52), pct: 52, grad: 'linear-gradient(90deg, #0ea5e9, #10b981)' },
    { name: '成交长期绑定', count: Math.max(2, Number(props.dash?.orderCount || 2)), pct: 34, grad: 'linear-gradient(90deg, #08cf8e, #059669)' }
  ]
})

const rankDist = computed(() => {
  const totalP = Math.max(10, Number(props.dash?.partnerCount || 2) * 5)
  return [
    { name: '金牌伙伴', threshold: '200万+', count: Math.max(1, Math.round(totalP * 0.14)), pct: 35, color: 'linear-gradient(90deg, #f59e0b, #fbbf24)' },
    { name: '银牌伙伴', threshold: '100万+', count: Math.max(2, Math.round(totalP * 0.24)), pct: 54, color: 'linear-gradient(90deg, #1d6dff, #60a5fa)' },
    { name: '铜牌伙伴', threshold: '50万+', count: Math.max(3, Math.round(totalP * 0.30)), pct: 72, color: 'linear-gradient(90deg, #08cf8e, #34d399)' },
    { name: '普通伙伴', threshold: '默认', count: Math.max(4, Math.round(totalP * 0.32)), pct: 86, color: 'linear-gradient(90deg, #64748b, #94a3b8)' }
  ]
})
</script>

<style scoped>
.charts-root {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.chart-row-main {
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) minmax(280px, 1fr);
  gap: 16px;
}
.chart-row-sub {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}
.chart-card {
  padding: 18px 20px;
}
.chart-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}
.chart-title {
  margin: 0 0 4px;
  font-size: 15px;
  font-weight: 700;
  color: #001d6c;
}
.chart-sub {
  font-size: 12px;
  color: #64748b;
}
.range-pills {
  display: inline-flex;
  background: rgba(0, 47, 167, 0.06);
  padding: 3px;
  border-radius: 999px;
  gap: 2px;
}
.r-pill {
  border: none;
  background: transparent;
  padding: 4px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  cursor: pointer;
  transition: all 0.2s;
}
.r-pill.active {
  background: #002fa7;
  color: #ffffff;
  box-shadow: 0 4px 12px rgba(0, 47, 167, 0.24);
}
.legend-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
  margin-bottom: 8px;
  font-size: 12px;
  color: #475569;
}
.lg-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.lg-dot {
  width: 9px;
  height: 9px;
  border-radius: 3px;
  display: inline-block;
  flex-shrink: 0;
}
.lg-line {
  width: 14px;
  height: 3px;
  border-radius: 2px;
  background: #0ea5e9;
  display: inline-block;
}
.lg-readout {
  margin-left: auto;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(0, 47, 167, 0.06);
  color: #001d6c;
  font-size: 12px;
}
.svg-wrap {
  width: 100%;
  overflow: hidden;
}
.trend-svg {
  width: 100%;
  height: 225px;
  display: block;
}
.bar-group {
  cursor: pointer;
}
.card-enter {
  opacity: 0;
  transform: translateY(18px) scale(0.985);
  transition:
    opacity 0.55s cubic-bezier(0.22, 1, 0.36, 1),
    transform 0.55s cubic-bezier(0.22, 1, 0.36, 1);
  transition-delay: var(--enter-delay, 0s);
}
.charts-root.is-ready .card-enter {
  opacity: 1;
  transform: translateY(0) scale(1);
}
.anim-bar {
  transition:
    height 0.72s cubic-bezier(0.22, 1, 0.36, 1),
    y 0.72s cubic-bezier(0.22, 1, 0.36, 1);
}
.anim-dot {
  transition: r 0.36s cubic-bezier(0.34, 1.56, 0.64, 1);
}
.anim-line {
  stroke-dasharray: 1400;
  stroke-dashoffset: 1400;
  transition: stroke-dashoffset 1.15s cubic-bezier(0.22, 1, 0.36, 1) 0.15s;
}
.anim-line.active {
  stroke-dashoffset: 0;
}
.anim-fade {
  opacity: 0;
  transition: opacity 0.9s ease-out 0.3s;
}
.anim-fade.active {
  opacity: 1;
}
.donut-layout {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-top: 12px;
}
.donut-wrap {
  position: relative;
  width: 164px;
  height: 164px;
  flex-shrink: 0;
}
.donut-svg {
  width: 100%;
  height: 100%;
}
.donut-seg {
  cursor: pointer;
  transition:
    stroke-dasharray 0.9s cubic-bezier(0.22, 1, 0.36, 1),
    stroke-width 0.22s ease,
    opacity 0.22s ease;
}
.donut-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
}
.dc-label {
  font-size: 12px;
  color: #64748b;
}
.dc-val {
  font-size: 24px;
  font-weight: 800;
  color: #001d6c;
  margin-top: 2px;
}
.donut-legend {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.dl-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 10px;
  border-radius: 10px;
  font-size: 13px;
  color: #334155;
  cursor: pointer;
  transition: background-color 0.2s;
}
.dl-row.active,
.dl-row:hover {
  background: rgba(0, 47, 167, 0.06);
  color: #001d6c;
}
.dl-left {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.stacked-bar {
  display: flex;
  height: 12px;
  border-radius: 999px;
  overflow: hidden;
  background: rgba(0, 47, 167, 0.08);
  margin: 12px 0 14px;
}
.sb-seg {
  height: 100%;
  transition: width 0.85s cubic-bezier(0.22, 1, 0.36, 1);
}
.metric-rows,
.funnel-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 10px;
}
.m-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  color: #334155;
}
.m-left {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.m-right {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.m-pct {
  font-size: 11px;
  padding: 2px 7px;
  border-radius: 999px;
  background: rgba(0, 47, 167, 0.07);
  color: #002fa7;
  font-weight: 600;
}
.f-row {
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.f-head {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: #334155;
}
.f-head small {
  color: #64748b;
  font-weight: 400;
}
.rank-hint {
  margin-left: 4px;
  font-size: 11px;
}
.f-track {
  height: 8px;
  border-radius: 999px;
  background: rgba(0, 47, 167, 0.08);
  overflow: hidden;
}
.f-fill {
  position: relative;
  height: 100%;
  border-radius: 999px;
  overflow: hidden;
  transition: width 0.88s cubic-bezier(0.22, 1, 0.36, 1);
}
.f-fill::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.45), transparent);
  transform: translateX(-100%);
  animation: barShimmer 2.8s ease-in-out infinite;
}
@keyframes barShimmer {
  0% { transform: translateX(-100%); }
  60%, 100% { transform: translateX(140%); }
}
@media (max-width: 1100px) {
  .chart-row-main { grid-template-columns: 1fr; }
  .chart-row-sub { grid-template-columns: 1fr; }
}
</style>

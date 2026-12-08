<template>
  <div class="winwin-bg" aria-hidden="true">
    <div class="aurora aurora-left"></div>
    <div class="aurora aurora-right"></div>
    <div class="aurora aurora-center"></div>
    <div class="tech-grid"></div>
    <canvas ref="canvasRef" class="winwin-canvas"></canvas>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'

const canvasRef = ref<HTMLCanvasElement | null>(null)
let rafId = 0
let cleanupFn: (() => void) | null = null

interface Node {
  x: number
  y: number
  vx: number
  vy: number
  r: number
  side: 'company' | 'partner' | 'nexus'
  phase: number
}

interface Pulse {
  t: number
  speed: number
  fromLeft: boolean
  curveOffset: number
}

onMounted(() => {
  const canvas = canvasRef.value
  if (!canvas) return
  const ctx = canvas.getContext('2d')
  if (!ctx) return

  const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  let width = 0
  let height = 0
  let dpr = Math.min(window.devicePixelRatio || 1, 2)
  let mx = 0.5
  let my = 0.5
  let nodes: Node[] = []
  let pulses: Pulse[] = []

  const resize = () => {
    width = window.innerWidth
    height = window.innerHeight
    canvas.width = Math.floor(width * dpr)
    canvas.height = Math.floor(height * dpr)
    canvas.style.width = width + 'px'
    canvas.style.height = height + 'px'
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    seedNodes()
  }

  const seedNodes = () => {
    const count = Math.min(72, Math.max(32, Math.floor((width * height) / 22000)))
    nodes = []
    for (let i = 0; i < count; i++) {
      const side: Node['side'] = i % 3 === 0 ? 'company' : i % 3 === 1 ? 'partner' : 'nexus'
      const x =
        side === 'company'
          ? Math.random() * width * 0.44
          : side === 'partner'
            ? width * 0.56 + Math.random() * width * 0.44
            : width * 0.25 + Math.random() * width * 0.5
      nodes.push({
        x,
        y: Math.random() * height,
        vx: (Math.random() - 0.5) * 0.35,
        vy: (Math.random() - 0.5) * 0.3,
        r: 1.8 + Math.random() * 2.4,
        side,
        phase: Math.random() * Math.PI * 2
      })
    }
    pulses = Array.from({ length: 14 }, (_, idx) => ({
      t: Math.random(),
      speed: 0.0022 + Math.random() * 0.0025,
      fromLeft: idx % 2 === 0,
      curveOffset: (Math.random() - 0.5) * 220
    }))
  }

  const onMove = (e: MouseEvent) => {
    mx = e.clientX / Math.max(1, width)
    my = e.clientY / Math.max(1, height)
  }

  window.addEventListener('resize', resize)
  window.addEventListener('mousemove', onMove, { passive: true })
  resize()

  let tick = 0
  const draw = () => {
    tick += reduced ? 0.002 : 0.012
    ctx.clearRect(0, 0, width, height)

    const cx = width * 0.5 + (mx - 0.5) * 28
    const cy = height * 0.48 + (my - 0.5) * 20
    const leftHub = { x: width * 0.16 + (mx - 0.5) * 18, y: height * 0.52 }
    const rightHub = { x: width * 0.84 + (mx - 0.5) * 18, y: height * 0.48 }

    // 1. Central Win-Win Orbital Rings (double interlocking holographic arcs)
    const baseR = Math.min(width, height) * 0.28
    for (let i = 0; i < 3; i++) {
      ctx.save()
      ctx.translate(cx, cy)
      ctx.rotate(tick * (i % 2 === 0 ? 0.18 : -0.14) + i * 0.9)
      ctx.scale(1.38, 0.56)
      ctx.beginPath()
      ctx.arc(0, 0, baseR + i * 34, 0, Math.PI * 2)
      ctx.strokeStyle = i === 1 ? 'rgba(56, 189, 248, 0.24)' : 'rgba(147, 197, 253, 0.15)'
      ctx.lineWidth = i === 1 ? 1.6 : 1
      ctx.setLineDash(i === 2 ? [10, 14] : [])
      ctx.stroke()
      ctx.restore()
    }

    // 2. Win-Win Infinity Energy Ribbon connecting Left Hub (Company) <-> Right Hub (Partner)
    ctx.save()
    const ribbonGrad = ctx.createLinearGradient(leftHub.x, leftHub.y, rightHub.x, rightHub.y)
    ribbonGrad.addColorStop(0, 'rgba(37, 99, 235, 0.08)')
    ribbonGrad.addColorStop(0.35, 'rgba(56, 189, 248, 0.34)')
    ribbonGrad.addColorStop(0.5, 'rgba(255, 255, 255, 0.45)')
    ribbonGrad.addColorStop(0.65, 'rgba(56, 189, 248, 0.34)')
    ribbonGrad.addColorStop(1, 'rgba(37, 99, 235, 0.08)')
    for (let k = -1; k <= 1; k++) {
      ctx.beginPath()
      const wave = Math.sin(tick * 1.4 + k) * 32
      ctx.moveTo(leftHub.x, leftHub.y)
      ctx.bezierCurveTo(
        width * 0.36, cy - 130 * k + wave,
        width * 0.64, cy + 130 * k - wave,
        rightHub.x, rightHub.y
      )
      ctx.strokeStyle = ribbonGrad
      ctx.lineWidth = k === 0 ? 1.8 : 1
      ctx.stroke()
    }
    ctx.restore()

    // 3. Bi-directional Value Pulses (Company <-> Partner)
    for (const p of pulses) {
      if (!reduced) {
        p.t += p.speed
        if (p.t > 1) p.t = 0
      }
      const u = p.fromLeft ? p.t : 1 - p.t
      const inv = 1 - u
      const x =
        inv * inv * inv * leftHub.x +
        3 * inv * inv * u * (width * 0.36) +
        3 * inv * u * u * (width * 0.64) +
        u * u * u * rightHub.x
      const y =
        inv * inv * inv * leftHub.y +
        3 * inv * inv * u * (cy - p.curveOffset) +
        3 * inv * u * u * (cy + p.curveOffset) +
        u * u * u * rightHub.y

      const glow = ctx.createRadialGradient(x, y, 0, x, y, 12)
      glow.addColorStop(0, p.fromLeft ? 'rgba(255,255,255,0.95)' : 'rgba(56,189,248,0.95)')
      glow.addColorStop(0.4, p.fromLeft ? 'rgba(96,165,250,0.5)' : 'rgba(56,189,248,0.45)')
      glow.addColorStop(1, 'rgba(0,47,167,0)')
      ctx.fillStyle = glow
      ctx.beginPath()
      ctx.arc(x, y, 12, 0, Math.PI * 2)
      ctx.fill()
    }

    // 4. Constellation Nodes & Dynamic Links
    const maxDist = Math.min(165, width * 0.14)
    for (const n of nodes) {
      if (!reduced) {
        n.x += n.vx
        n.y += n.vy
        if (n.x < 0 || n.x > width) n.vx *= -1
        if (n.y < 0 || n.y > height) n.vy *= -1
      }
    }

    for (let i = 0; i < nodes.length; i++) {
      const a = nodes[i]
      for (let j = i + 1; j < nodes.length; j++) {
        const b = nodes[j]
        const dx = a.x - b.x
        const dy = a.y - b.y
        const dist = Math.hypot(dx, dy)
        if (dist < maxDist) {
          const alpha = (1 - dist / maxDist) * 0.28
          ctx.strokeStyle =
            a.side !== b.side
              ? `rgba(56, 189, 248, ${alpha * 1.25})`
              : `rgba(147, 197, 253, ${alpha})`
          ctx.lineWidth = a.side !== b.side ? 1.1 : 0.75
          ctx.beginPath()
          ctx.moveTo(a.x, a.y)
          ctx.lineTo(b.x, b.y)
          ctx.stroke()
        }
      }
    }

    for (const n of nodes) {
      const pulseR = n.r + Math.sin(tick * 2 + n.phase) * 0.65
      ctx.beginPath()
      ctx.arc(n.x, n.y, Math.max(1, pulseR), 0, Math.PI * 2)
      ctx.fillStyle =
        n.side === 'company'
          ? 'rgba(219, 234, 254, 0.9)'
          : n.side === 'partner'
            ? 'rgba(56, 189, 248, 0.92)'
            : 'rgba(255, 255, 255, 0.88)'
      ctx.fill()
    }

    rafId = requestAnimationFrame(draw)
  }

  rafId = requestAnimationFrame(draw)
  cleanupFn = () => {
    cancelAnimationFrame(rafId)
    window.removeEventListener('resize', resize)
    window.removeEventListener('mousemove', onMove)
  }
})

onUnmounted(() => {
  cleanupFn?.()
})
</script>

<style scoped>
.winwin-bg {
  position: fixed;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  background: radial-gradient(circle at 50% 35%, #072882 0%, #03154b 52%, #020a26 100%);
}
.winwin-canvas {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  display: block;
}
.aurora {
  position: absolute;
  border-radius: 999px;
  filter: blur(88px);
  opacity: 0.55;
  pointer-events: none;
  animation: drift 14s ease-in-out infinite alternate;
}
.aurora-left {
  width: 46vw;
  height: 46vw;
  left: -12vw;
  top: -10vw;
  background: radial-gradient(circle, rgba(0, 47, 167, 0.95), rgba(37, 99, 235, 0.25) 65%, transparent 75%);
}
.aurora-right {
  width: 44vw;
  height: 44vw;
  right: -12vw;
  bottom: -14vw;
  background: radial-gradient(circle, rgba(14, 165, 233, 0.8), rgba(0, 47, 167, 0.25) 65%, transparent 75%);
  animation-delay: -5s;
}
.aurora-center {
  width: 34vw;
  height: 34vw;
  left: 33vw;
  top: 26vh;
  background: radial-gradient(circle, rgba(56, 189, 248, 0.38), rgba(0, 47, 167, 0.1) 65%, transparent 75%);
  animation-delay: -9s;
}
.tech-grid {
  position: absolute;
  left: -20%;
  right: -20%;
  bottom: -18%;
  height: 54vh;
  background-image:
    linear-gradient(rgba(56, 189, 248, 0.15) 1px, transparent 1px),
    linear-gradient(90deg, rgba(56, 189, 248, 0.15) 1px, transparent 1px);
  background-size: 56px 56px;
  transform: perspective(640px) rotateX(68deg);
  mask-image: linear-gradient(to top, rgba(0, 0, 0, 0.72), transparent 82%);
  -webkit-mask-image: linear-gradient(to top, rgba(0, 0, 0, 0.72), transparent 82%);
  animation: gridScroll 16s linear infinite;
}
@keyframes drift {
  0% { transform: translate3d(0, 0, 0) scale(1); }
  100% { transform: translate3d(32px, -24px, 0) scale(1.1); }
}
@keyframes gridScroll {
  0% { background-position: 0 0; }
  100% { background-position: 0 56px; }
}
</style>

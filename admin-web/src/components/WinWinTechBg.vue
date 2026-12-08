<template>
  <div class="winwin-bg" aria-hidden="true">
    <div class="aurora aurora-tr"></div>
    <div class="aurora aurora-bl"></div>
    <div class="aurora aurora-mid"></div>
    <canvas ref="canvasRef" class="winwin-canvas"></canvas>
    <div class="vignette"></div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'

const canvasRef = ref<HTMLCanvasElement | null>(null)
let rafId = 0
let cleanupFn: (() => void) | null = null

interface MapDot {
  nx: number
  ny: number
  phase: number
  size: number
}

interface Hub {
  nx: number
  ny: number
  color: string
  phase: number
}

interface FlightArc {
  from: number
  to: number
  t: number
  speed: number
  arcLift: number
  color: string
}

interface Spark {
  x: number
  y: number
  vx: number
  vy: number
  r: number
  color: string
  phase: number
}

interface WaveRunner {
  wave: 'blue' | 'green'
  u: number
  speed: number
  lane: number
}

// Compact procedural world-map mask (rectangles/ellipses in normalized [0..1] map box)
function isLand(u: number, v: number): boolean {
  const blobs: Array<[number, number, number, number]> = [
    // North America
    [0.14, 0.28, 0.11, 0.14],
    [0.21, 0.36, 0.08, 0.10],
    [0.18, 0.48, 0.04, 0.07],
    // Greenland
    [0.32, 0.14, 0.05, 0.06],
    // South America
    [0.26, 0.64, 0.05, 0.11],
    [0.28, 0.78, 0.035, 0.11],
    // Europe
    [0.48, 0.28, 0.07, 0.09],
    [0.54, 0.24, 0.06, 0.07],
    // Africa
    [0.49, 0.50, 0.075, 0.13],
    [0.53, 0.67, 0.045, 0.11],
    // Asia
    [0.64, 0.27, 0.14, 0.12],
    [0.74, 0.36, 0.11, 0.12],
    [0.66, 0.44, 0.06, 0.09],
    [0.80, 0.49, 0.05, 0.07],
    // Oceania
    [0.82, 0.72, 0.065, 0.075]
  ]
  for (const [cx, cy, rx, ry] of blobs) {
    const dx = (u - cx) / rx
    const dy = (v - cy) / ry
    if (dx * dx + dy * dy <= 1) return true
  }
  return false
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
  let targetMx = 0.5
  let targetMy = 0.5
  let mx = 0.5
  let my = 0.5

  // Build dotted world map once
  const mapDots: MapDot[] = []
  const mapCols = 86
  const mapRows = 42
  for (let r = 0; r < mapRows; r++) {
    for (let c = 0; c < mapCols; c++) {
      const u = c / (mapCols - 1)
      const v = r / (mapRows - 1)
      if (isLand(u, v)) {
        mapDots.push({
          nx: u,
          ny: v,
          phase: (c * 0.27 + r * 0.41) % (Math.PI * 2),
          size: 1.05 + ((c * 13 + r * 7) % 3) * 0.25
        })
      }
    }
  }

  const hubs: Hub[] = [
    { nx: 0.19, ny: 0.34, color: '#38bdf8', phase: 0.2 },
    { nx: 0.27, ny: 0.66, color: '#34d399', phase: 1.4 },
    { nx: 0.49, ny: 0.29, color: '#60a5fa', phase: 2.3 },
    { nx: 0.52, ny: 0.55, color: '#38bdf8', phase: 3.1 },
    { nx: 0.68, ny: 0.33, color: '#22d3ee', phase: 4.0 },
    { nx: 0.78, ny: 0.42, color: '#34d399', phase: 4.9 },
    { nx: 0.83, ny: 0.72, color: '#60a5fa', phase: 5.7 }
  ]

  const flightArcs: FlightArc[] = [
    { from: 0, to: 2, t: 0.12, speed: 0.0034, arcLift: 74, color: '#60a5fa' },
    { from: 2, to: 4, t: 0.45, speed: 0.0040, arcLift: 62, color: '#38bdf8' },
    { from: 4, to: 5, t: 0.72, speed: 0.0048, arcLift: 46, color: '#34d399' },
    { from: 0, to: 3, t: 0.28, speed: 0.0029, arcLift: 85, color: '#38bdf8' },
    { from: 3, to: 5, t: 0.62, speed: 0.0036, arcLift: 68, color: '#2dd4bf' },
    { from: 5, to: 6, t: 0.88, speed: 0.0042, arcLift: 52, color: '#34d399' },
    { from: 1, to: 2, t: 0.05, speed: 0.0027, arcLift: 92, color: '#60a5fa' }
  ]

  const waveRunners: WaveRunner[] = Array.from({ length: 16 }, (_, idx) => ({
    wave: idx % 2 === 0 ? 'blue' : 'green',
    u: (idx / 16) % 1,
    speed: 0.0026 + (idx % 5) * 0.00055,
    lane: (idx % 3) - 1
  }))

  let sparks: Spark[] = []

  const seedSparks = () => {
    const count = Math.min(54, Math.max(24, Math.floor((width * height) / 28000)))
    sparks = Array.from({ length: count }, (_, i) => ({
      x: Math.random() * width,
      y: height * (0.28 + Math.random() * 0.68),
      vx: 0.18 + Math.random() * 0.42,
      vy: -(0.12 + Math.random() * 0.34),
      r: 1.0 + Math.random() * 2.1,
      color: i % 3 === 0 ? '#34d399' : i % 3 === 1 ? '#38bdf8' : '#e0f2fe',
      phase: Math.random() * Math.PI * 2
    }))
  }

  const resize = () => {
    width = window.innerWidth
    height = window.innerHeight
    dpr = Math.min(window.devicePixelRatio || 1, 2)
    canvas.width = Math.floor(width * dpr)
    canvas.height = Math.floor(height * dpr)
    canvas.style.width = width + 'px'
    canvas.style.height = height + 'px'
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    seedSparks()
  }

  const onMove = (e: MouseEvent) => {
    targetMx = e.clientX / Math.max(1, width)
    targetMy = e.clientY / Math.max(1, height)
  }

  window.addEventListener('resize', resize)
  window.addEventListener('mousemove', onMove, { passive: true })
  resize()

  // Wave surface helper: returns center Y & ribbon half-thickness at normalized x in [0..1]
  const blueWave = (u: number, t: number) => {
    const baseY = height * 0.695
    const amp = Math.min(height * 0.115, 108)
    const y =
      baseY -
      Math.sin(u * Math.PI * 2.15 - t * 1.18) * amp +
      Math.cos(u * Math.PI * 1.15 - t * 0.62) * (amp * 0.24)
    const thick = (26 + Math.sin(u * Math.PI * 2.4 - t * 0.85) * 16 + Math.sin(u * Math.PI) * 20) * (height / 860)
    return { y, thick: Math.max(14, thick) }
  }

  const greenWave = (u: number, t: number) => {
    const baseY = height * 0.685
    const amp = Math.min(height * 0.132, 124)
    const y =
      baseY +
      Math.sin(u * Math.PI * 2.05 - t * 1.02 + 0.55) * amp -
      Math.sin(u * Math.PI * 0.9 - t * 0.48) * (amp * 0.22) -
      u * height * 0.055
    const thick = (24 + Math.cos(u * Math.PI * 2.2 - t * 0.92) * 16 + Math.sin(u * Math.PI) * 22) * (height / 860)
    return { y, thick: Math.max(14, thick) }
  }

  const drawMeshWave = (
    fn: (u: number, t: number) => { y: number; thick: number },
    t: number,
    palette: {
      fillTop: string
      fillMid: string
      fillBot: string
      meshLine: string
      edgeCore: string
      edgeGlow: string
      nodeColor: string
    },
    parallaxX: number,
    parallaxY: number
  ) => {
    const cols = 34
    const rows = 4
    const pts: Array<Array<{ x: number; y: number; u: number; r: number }>> = []

    for (let c = 0; c <= cols; c++) {
      const u = -0.05 + (c / cols) * 1.12
      const x = u * width + parallaxX
      const { y: cy, thick } = fn(u, t)
      const colPts: Array<{ x: number; y: number; u: number; r: number }> = []
      for (let r = 0; r <= rows; r++) {
        const frac = r / rows - 0.5 // -0.5 .. 0.5
        const ripple = Math.sin(u * 14 - t * 2.1 + r * 1.3) * 3.5
        colPts.push({
          x,
          y: cy + frac * thick * 2 + ripple + parallaxY,
          u,
          r
        })
      }
      pts.push(colPts)
    }

    // 1. Translucent glowing ribbon body fill
    ctx.save()
    ctx.beginPath()
    for (let c = 0; c <= cols; c++) {
      const p = pts[c][0]
      if (c === 0) ctx.moveTo(p.x, p.y)
      else ctx.lineTo(p.x, p.y)
    }
    for (let c = cols; c >= 0; c--) {
      const p = pts[c][rows]
      ctx.lineTo(p.x, p.y)
    }
    ctx.closePath()
    const bodyGrad = ctx.createLinearGradient(0, height * 0.45, width, height * 0.88)
    bodyGrad.addColorStop(0, palette.fillTop)
    bodyGrad.addColorStop(0.5, palette.fillMid)
    bodyGrad.addColorStop(1, palette.fillBot)
    ctx.fillStyle = bodyGrad
    ctx.fill()
    ctx.restore()

    // 2. Triangulated polygonal constellation mesh inside the wave
    ctx.save()
    ctx.strokeStyle = palette.meshLine
    ctx.lineWidth = 0.85
    ctx.beginPath()
    for (let c = 0; c < cols; c++) {
      for (let r = 0; r < rows; r++) {
        const p00 = pts[c][r]
        const p10 = pts[c + 1][r]
        const p01 = pts[c][r + 1]
        const p11 = pts[c + 1][r + 1]
        // Horizontal & vertical mesh edges
        ctx.moveTo(p00.x, p00.y)
        ctx.lineTo(p10.x, p10.y)
        ctx.moveTo(p00.x, p00.y)
        ctx.lineTo(p01.x, p01.y)
        // Alternating diagonal triangulation
        if ((c + r) % 2 === 0) {
          ctx.moveTo(p00.x, p00.y)
          ctx.lineTo(p11.x, p11.y)
        } else {
          ctx.moveTo(p10.x, p10.y)
          ctx.lineTo(p01.x, p01.y)
        }
      }
    }
    ctx.stroke()
    ctx.restore()

    // 3. Bright glowing outer & inner luminous wave ribbons
    ctx.save()
    ctx.globalCompositeOperation = 'lighter'
    for (const rowIdx of [0, Math.floor(rows / 2), rows]) {
      // Soft bloom pass
      ctx.beginPath()
      for (let c = 0; c <= cols; c++) {
        const p = pts[c][rowIdx]
        if (c === 0) ctx.moveTo(p.x, p.y)
        else ctx.lineTo(p.x, p.y)
      }
      ctx.strokeStyle = palette.edgeGlow
      ctx.lineWidth = rowIdx === Math.floor(rows / 2) ? 3.5 : 6.5
      ctx.stroke()

      // Crisp hot core pass
      ctx.beginPath()
      for (let c = 0; c <= cols; c++) {
        const p = pts[c][rowIdx]
        if (c === 0) ctx.moveTo(p.x, p.y)
        else ctx.lineTo(p.x, p.y)
      }
      ctx.strokeStyle = palette.edgeCore
      ctx.lineWidth = rowIdx === Math.floor(rows / 2) ? 1.1 : 1.9
      ctx.stroke()
    }

    // 4. Sparkling mesh vertex nodes
    for (let c = 1; c < cols; c += 2) {
      for (let r = 0; r <= rows; r += 2) {
        const p = pts[c][r]
        const pulse = 0.55 + 0.45 * Math.sin(t * 3.1 + c * 0.7 + r * 1.5)
        const rad = (r === 0 || r === rows ? 2.1 : 1.5) + pulse * 1.1
        ctx.beginPath()
        ctx.arc(p.x, p.y, rad, 0, Math.PI * 2)
        ctx.fillStyle = palette.nodeColor
        ctx.fill()
      }
    }
    ctx.restore()
  }

  let tick = 0
  const draw = () => {
    tick += reduced ? 0.002 : 0.014
    mx += (targetMx - mx) * 0.05
    my += (targetMy - my) * 0.05

    ctx.clearRect(0, 0, width, height)

    const px = (mx - 0.5) * 26
    const py = (my - 0.5) * 18

    // --- Layer 1: Perspective Dotted Horizon Floor (bottom-left to center) ---
    ctx.save()
    const horizonY = height * 0.76
    const floorRows = 16
    const floorCols = 34
    const scrollPhase = (tick * 0.55) % 1
    for (let r = 0; r < floorRows; r++) {
      const depth = (r + scrollPhase) / floorRows // 0 near horizon .. 1 near viewer
      const persp = depth * depth
      const y = horizonY + persp * (height * 0.28) + py * 0.3
      const spread = width * (0.45 + persp * 0.78)
      const originX = width * 0.24 - spread * 0.36 + px * 0.4
      const alpha = Math.sin(depth * Math.PI) * 0.42
      for (let c = 0; c < floorCols; c++) {
        const u = c / (floorCols - 1)
        const x = originX + u * spread
        if (x < -10 || x > width + 10) continue
        const dotR = 0.7 + persp * 1.65
        ctx.fillStyle = c % 4 === 0
          ? `rgba(16, 224, 152, ${alpha})`
          : `rgba(56, 189, 248, ${alpha})`
        ctx.beginPath()
        ctx.arc(x, y, dotR, 0, Math.PI * 2)
        ctx.fill()
      }
    }
    ctx.restore()

    // --- Layer 2: Dotted World Map & Global Hub Flight Arcs ---
    const mapW = Math.min(width * 0.56, 760)
    const mapH = mapW * 0.48
    const mapX = width * 0.045 + px * 0.45
    const mapY = height * 0.33 + py * 0.35

    ctx.save()
    for (const d of mapDots) {
      const x = mapX + d.nx * mapW
      const y = mapY + d.ny * mapH
      const twinkle = 0.16 + 0.16 * Math.sin(tick * 2.2 + d.phase)
      ctx.fillStyle = `rgba(96, 165, 250, ${twinkle})`
      ctx.beginPath()
      ctx.arc(x, y, d.size, 0, Math.PI * 2)
      ctx.fill()
    }

    // Animated parabolic data arcs between world hubs
    ctx.globalCompositeOperation = 'lighter'
    for (const arc of flightArcs) {
      if (!reduced) {
        arc.t += arc.speed
        if (arc.t > 1) arc.t = 0
      }
      const h1 = hubs[arc.from]
      const h2 = hubs[arc.to]
      const x1 = mapX + h1.nx * mapW
      const y1 = mapY + h1.ny * mapH
      const x2 = mapX + h2.nx * mapW
      const y2 = mapY + h2.ny * mapH
      const cx = (x1 + x2) * 0.5
      const cy = Math.min(y1, y2) - arc.arcLift

      // Faint arc track
      ctx.beginPath()
      ctx.moveTo(x1, y1)
      ctx.quadraticCurveTo(cx, cy, x2, y2)
      ctx.strokeStyle = 'rgba(96, 165, 250, 0.22)'
      ctx.lineWidth = 1.05
      ctx.stroke()

      // Moving luminous comet tail along arc
      const trailSteps = 10
      for (let s = 0; s < trailSteps; s++) {
        const u = Math.max(0, arc.t - s * 0.016)
        const inv = 1 - u
        const pxArc = inv * inv * x1 + 2 * inv * u * cx + u * u * x2
        const pyArc = inv * inv * y1 + 2 * inv * u * cy + u * u * y2
        const a = (1 - s / trailSteps) * 0.85
        const rad = (1 - s / trailSteps) * 3.1 + 0.5
        ctx.beginPath()
        ctx.arc(pxArc, pyArc, rad, 0, Math.PI * 2)
        ctx.fillStyle = s === 0 ? '#ffffff' : `rgba(56, 189, 248, ${a})`
        ctx.fill()
      }
    }

    // Pulsing hub beacons
    for (const h of hubs) {
      const hx = mapX + h.nx * mapW
      const hy = mapY + h.ny * mapH
      const ringProgress = (tick * 0.45 + h.phase) % 1
      const ringR = 4 + ringProgress * 22
      ctx.beginPath()
      ctx.arc(hx, hy, ringR, 0, Math.PI * 2)
      ctx.strokeStyle = `rgba(125, 211, 252, ${(1 - ringProgress) * 0.45})`
      ctx.lineWidth = 1.1
      ctx.stroke()

      const hubGlow = ctx.createRadialGradient(hx, hy, 0, hx, hy, 12)
      hubGlow.addColorStop(0, 'rgba(255, 255, 255, 0.96)')
      hubGlow.addColorStop(0.35, 'rgba(56, 189, 248, 0.65)')
      hubGlow.addColorStop(1, 'rgba(0, 47, 167, 0)')
      ctx.fillStyle = hubGlow
      ctx.beginPath()
      ctx.arc(hx, hy, 12, 0, Math.PI * 2)
      ctx.fill()
    }
    ctx.restore()

    // --- Layer 3: Dual Intertwined Glowing 3D Mesh Energy Waves ---
    // Emerald Wave (back/intertwined)
    drawMeshWave(
      greenWave,
      tick,
      {
        fillTop: 'rgba(6, 182, 132, 0.14)',
        fillMid: 'rgba(16, 232, 158, 0.24)',
        fillBot: 'rgba(0, 196, 140, 0.10)',
        meshLine: 'rgba(110, 255, 206, 0.30)',
        edgeGlow: 'rgba(16, 232, 158, 0.34)',
        edgeCore: 'rgba(209, 255, 238, 0.90)',
        nodeColor: 'rgba(167, 255, 224, 0.92)'
      },
      px * 0.8,
      py * 0.6
    )

    // Electric Klein-Blue Wave (front/intertwined)
    drawMeshWave(
      blueWave,
      tick,
      {
        fillTop: 'rgba(22, 104, 255, 0.16)',
        fillMid: 'rgba(37, 135, 255, 0.28)',
        fillBot: 'rgba(56, 189, 248, 0.14)',
        meshLine: 'rgba(147, 210, 255, 0.34)',
        edgeGlow: 'rgba(37, 145, 255, 0.42)',
        edgeCore: 'rgba(219, 244, 255, 0.95)',
        nodeColor: 'rgba(186, 230, 255, 0.95)'
      },
      px * 1.15,
      py * 0.85
    )

    // --- Layer 4: High-Speed Energy Packets Racing Along Both Waves ---
    ctx.save()
    ctx.globalCompositeOperation = 'lighter'
    for (const r of waveRunners) {
      if (!reduced) {
        r.u += r.speed
        if (r.u > 1.08) r.u = -0.06
      }
      const fn = r.wave === 'blue' ? blueWave : greenWave
      const { y: wy, thick } = fn(r.u, tick)
      const x = r.u * width + px * (r.wave === 'blue' ? 1.15 : 0.8)
      const y = wy + r.lane * thick * 0.85 + py * 0.7

      const glow = ctx.createRadialGradient(x, y, 0, x, y, 16)
      glow.addColorStop(0, 'rgba(255, 255, 255, 0.98)')
      glow.addColorStop(0.35, r.wave === 'blue' ? 'rgba(56, 189, 248, 0.72)' : 'rgba(16, 232, 158, 0.72)')
      glow.addColorStop(1, 'rgba(0, 47, 167, 0)')
      ctx.fillStyle = glow
      ctx.beginPath()
      ctx.arc(x, y, 16, 0, Math.PI * 2)
      ctx.fill()
    }
    ctx.restore()

    // --- Layer 5: Floating Ambient Energy Sparks ---
    ctx.save()
    ctx.globalCompositeOperation = 'lighter'
    for (const s of sparks) {
      if (!reduced) {
        s.x += s.vx
        s.y += s.vy
        if (s.x > width + 20) s.x = -10
        if (s.y < -20) {
          s.y = height + 10
          s.x = Math.random() * width
        }
      }
      const alpha = 0.35 + 0.55 * Math.sin(tick * 2.5 + s.phase)
      ctx.globalAlpha = Math.max(0.1, alpha)
      ctx.fillStyle = s.color
      ctx.beginPath()
      ctx.arc(s.x, s.y, s.r, 0, Math.PI * 2)
      ctx.fill()
    }
    ctx.restore()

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
  background: radial-gradient(circle at 72% 28%, #07226b 0%, #041342 46%, #020922 100%);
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
  filter: blur(96px);
  pointer-events: none;
  animation: auraDrift 12s ease-in-out infinite alternate;
}
.aurora-tr {
  width: 44vw;
  height: 44vw;
  right: -8vw;
  top: -12vw;
  opacity: 0.45;
  background: radial-gradient(circle, rgba(29, 109, 255, 0.85), rgba(0, 47, 167, 0.2) 65%, transparent 75%);
}
.aurora-bl {
  width: 46vw;
  height: 36vw;
  left: -8vw;
  bottom: -10vw;
  opacity: 0.48;
  background: radial-gradient(circle, rgba(0, 217, 146, 0.52), rgba(14, 165, 233, 0.25) 60%, transparent 76%);
  animation-delay: -4s;
}
.aurora-mid {
  width: 36vw;
  height: 36vw;
  left: 30vw;
  top: 38vh;
  opacity: 0.36;
  background: radial-gradient(circle, rgba(37, 145, 255, 0.48), rgba(16, 224, 152, 0.16) 62%, transparent 76%);
  animation-delay: -7.5s;
}
.vignette {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: radial-gradient(ellipse at center, transparent 52%, rgba(1, 6, 22, 0.56) 100%);
}
@keyframes auraDrift {
  0% { transform: translate3d(0, 0, 0) scale(1); }
  100% { transform: translate3d(36px, -22px, 0) scale(1.12); }
}
</style>

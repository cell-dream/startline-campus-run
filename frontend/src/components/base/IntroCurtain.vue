<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

defineOptions({ name: 'IntroCurtain' })
const emit = defineEmits(['done'])

const CURTAIN_KEY = 'startline_intro_pending'
const MARKS = 'StartLine'
const START_LEN = 'Start'.length
const TYPE_STEP = 70
const TAG_DELAY = 180
const EXIT_DWELL = 650
const EXIT_DURATION = 500
const FONT_FALLBACK = 700

const overlayRef = ref(null)
const typed = ref('')
const typedStart = computed(() => typed.value.slice(0, START_LEN))
const typedLine = computed(() => typed.value.slice(START_LEN))
const tagVisible = ref(false)
const cursorVisible = ref(true)
const exiting = ref(false)

let timers = []
let fallbackTimer = null
let finished = false
let started = false
let fontResolved = false
let originalOverflow = ''
let originalPaddingRight = ''

function later(fn, ms) {
  const id = setTimeout(fn, ms)
  timers.push(id)
  return id
}

function clearTimers() {
  timers.forEach((id) => clearTimeout(id))
  timers = []
  clearTimeout(fallbackTimer)
}

function restoreScroll() {
  const root = document.documentElement
  root.style.overflow = originalOverflow
  root.style.paddingRight = originalPaddingRight
}

function finish() {
  if (finished) return
  finished = true
  clearTimers()
  restoreScroll()
  try {
    sessionStorage.removeItem(CURTAIN_KEY)
  } catch {
    // 忽略隐私模式下的存储异常
  }
  emit('done')
}

function exit() {
  if (exiting.value || finished) return
  exiting.value = true
  cursorVisible.value = false
  // animationend 兜底，避免后台标签页或动画被禁用时遮挡页面
  fallbackTimer = setTimeout(finish, EXIT_DURATION + 120)
}

function type(index = 0) {
  if (exiting.value || finished) return
  if (index <= MARKS.length) {
    typed.value = MARKS.slice(0, index)
    later(() => type(index + 1), TYPE_STEP)
  } else {
    typed.value = MARKS
    later(exit, EXIT_DWELL)
  }
}

function begin() {
  if (started || exiting.value || finished) return
  started = true
  later(() => {
    tagVisible.value = true
  }, TAG_DELAY)
  type(0)
}

function handleAnimationEnd(event) {
  if (exiting.value && event.target?.classList?.contains('intro-curtain__panel')) {
    finish()
  }
}

onMounted(() => {
  if (typeof window === 'undefined') {
    emit('done')
    return
  }
  const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches
  const isSmallScreen = window.matchMedia?.('(max-width: 768px)')?.matches
  if (isSmallScreen || reduced) {
    try {
      sessionStorage.removeItem(CURTAIN_KEY)
    } catch {
      // 忽略存储异常
    }
    emit('done')
    return
  }

  const root = document.documentElement
  originalOverflow = root.style.overflow
  originalPaddingRight = root.style.paddingRight
  const scrollbarWidth = window.innerWidth - root.clientWidth
  root.style.overflow = 'hidden'
  if (scrollbarWidth > 0) {
    root.style.paddingRight = `${scrollbarWidth}px`
  }

  const startOnce = () => {
    if (fontResolved) return
    fontResolved = true
    begin()
  }
  if (document.fonts?.load) {
    Promise.all([
      document.fonts.load('800 1em "Segoe UI"'),
      document.fonts.load('700 1em "Noto Sans SC"')
    ])
      .then(startOnce)
      .catch(startOnce)
  } else {
    startOnce()
  }
  later(startOnce, FONT_FALLBACK)
})

onBeforeUnmount(() => {
  clearTimers()
  restoreScroll()
})
</script>

<template>
  <div
    ref="overlayRef"
    class="intro-curtain"
    :class="{ 'intro-curtain--exit': exiting }"
    role="dialog"
    aria-label="开场动画"
    @animationend="handleAnimationEnd"
  >
    <div class="intro-curtain__panel intro-curtain__panel--a" aria-hidden="true" />
    <div class="intro-curtain__panel intro-curtain__panel--b" aria-hidden="true" />
    <div class="intro-curtain__content">
      <button class="intro-curtain__skip" type="button" @click="exit">SKIP</button>
      <div class="intro-curtain__inner">
        <div class="intro-curtain__marks">
          <span class="intro-curtain__start">{{ typedStart }}</span>
          <span class="intro-curtain__line">{{ typedLine }}</span>
          <span v-if="cursorVisible" class="intro-curtain__cursor" />
        </div>
        <div class="intro-curtain__tag" :class="{ 'intro-curtain__tag--show': tagVisible }">
          起跑，就现在。
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.intro-curtain {
  position: fixed;
  inset: 0;
  z-index: 99999;
  overflow: hidden;
  background: var(--sl-color-primary, #14532d);
}

.intro-curtain--exit {
  pointer-events: none;
  background: transparent;
}

.intro-curtain__panel {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: var(--sl-color-primary, #14532d);
  will-change: transform;
}

/* 沿对角线（左下 → 右上）切成左上、右下两块三角幕布 */
.intro-curtain__panel--a {
  clip-path: polygon(0 0, 100% 0, 0 100%);
}

.intro-curtain__panel--b {
  clip-path: polygon(100% 0, 100% 100%, 0 100%);
}

.intro-curtain--exit .intro-curtain__panel--a {
  animation: intro-curtain-split-a 0.5s cubic-bezier(0.4, 0, 0.2, 1) forwards;
}

.intro-curtain--exit .intro-curtain__panel--b {
  animation: intro-curtain-split-b 0.5s cubic-bezier(0.4, 0, 0.2, 1) forwards;
}

@keyframes intro-curtain-split-a {
  from {
    transform: translate3d(0, 0, 0);
  }
  to {
    transform: translate3d(-100%, -100%, 0);
  }
}

@keyframes intro-curtain-split-b {
  from {
    transform: translate3d(0, 0, 0);
  }
  to {
    transform: translate3d(100%, 100%, 0);
  }
}

.intro-curtain__content {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding-top: env(safe-area-inset-top);
  pointer-events: none;
}

.intro-curtain--exit .intro-curtain__content {
  animation: intro-curtain-content-out 0.22s ease forwards;
}

@keyframes intro-curtain-content-out {
  from {
    opacity: 1;
    transform: scale(1);
  }
  to {
    opacity: 0;
    transform: scale(0.96);
  }
}

.intro-curtain__inner {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
  padding: 0 16px;
  text-align: center;
}

.intro-curtain__marks {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: 'Segoe UI', 'Helvetica Neue', Arial, sans-serif;
  font-size: clamp(40px, 10.5vw, 132px);
  line-height: 1;
  letter-spacing: -0.02em;
  white-space: nowrap;
}

.intro-curtain__start {
  font-weight: 800;
  color: #ffffff;
}

.intro-curtain__line {
  font-weight: 400;
  color: #d9f99d;
}

.intro-curtain__cursor {
  position: absolute;
  top: 50%;
  left: 100%;
  width: 0.07em;
  height: 0.92em;
  margin-left: 0.05em;
  background: #d9f99d;
  transform: translateY(-50%);
  animation: intro-curtain-blink 0.5s steps(1) infinite;
}

@keyframes intro-curtain-blink {
  50% {
    opacity: 0;
  }
}

.intro-curtain__tag {
  width: 100%;
  padding-left: 0.76em;
  margin-top: clamp(16px, 3.6vw, 36px);
  font-size: clamp(18px, 5.2vw, 46px);
  font-weight: 700;
  letter-spacing: 0.08em;
  color: #ffffff;
  text-align: center;
  white-space: nowrap;
  opacity: 0;
  transition: opacity 0.6s ease;
}

.intro-curtain__tag--show {
  opacity: 1;
}

.intro-curtain__skip {
  position: absolute;
  top: 18px;
  right: 18px;
  padding: 7px 15px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.14em;
  color: #ffffff;
  cursor: pointer;
  pointer-events: auto;
  background: transparent;
  border: 1px solid rgba(255, 255, 255, 0.45);
  border-radius: 4px;
}

.intro-curtain__skip:hover {
  background: rgba(255, 255, 255, 0.1);
}

@media (max-width: 600px) {
  .intro-curtain__skip {
    top: 12px;
    right: 12px;
  }
}
</style>

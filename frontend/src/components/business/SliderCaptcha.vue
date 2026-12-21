<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  calcCaptchaX,
  calcMaxKnobX,
  calcMaxPieceX,
  calcRatio,
  clamp,
  normalizeCaptchaImage
} from '@/utils/sliderCaptcha'

defineOptions({ name: 'SliderCaptcha' })

const props = defineProps({
  captchaKey: { type: String, default: '' },
  bgImage: { type: String, default: '' },
  pieceImage: { type: String, default: '' },
  bgWidth: { type: Number, default: 300 },
  bgHeight: { type: Number, default: 160 },
  pieceSize: { type: Number, default: 46 },
  pieceY: { type: Number, default: 0 },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['confirm', 'refresh'])

const KNOB_WIDTH = 40
const TRACK_INSET = 4

const trackRef = ref(null)
const knobRef = ref(null)
const knobX = ref(0)
const trackWidth = ref(0)
const dragging = ref(false)
const moved = ref(false)
const loadFailed = ref(false)
const activePointerId = ref(null)
let dragStartX = 0
let dragStartKnobX = 0
let resizeObserver = null

const bgSrc = computed(() => normalizeCaptchaImage(props.bgImage))
const pieceSrc = computed(() => normalizeCaptchaImage(props.pieceImage))
const safeBgWidth = computed(() => Math.max(1, Number(props.bgWidth) || 300))
const safeBgHeight = computed(() => Math.max(1, Number(props.bgHeight) || 160))
const safePieceSize = computed(() => Math.max(0, Number(props.pieceSize) || 0))

const maxPieceX = computed(() => calcMaxPieceX(safeBgWidth.value, safePieceSize.value))
const maxKnobX = computed(() =>
  calcMaxKnobX(Math.max(0, trackWidth.value - TRACK_INSET * 2), KNOB_WIDTH)
)
const ratio = computed(() => calcRatio(knobX.value, maxKnobX.value))

const hasImage = computed(() => Boolean(bgSrc.value && pieceSrc.value))
const isReady = computed(() => !props.loading && hasImage.value && !loadFailed.value)
const showError = computed(() => !props.loading && (!hasImage.value || loadFailed.value))

const stageStyle = computed(() => ({
  aspectRatio: `${safeBgWidth.value} / ${safeBgHeight.value}`
}))

const pieceStyle = computed(() => {
  const pieceX = ratio.value * maxPieceX.value
  const pieceY = Number(props.pieceY) || 0
  return {
    left: `${(pieceX / safeBgWidth.value) * 100}%`,
    top: `${(pieceY / safeBgHeight.value) * 100}%`,
    width: `${(safePieceSize.value / safeBgWidth.value) * 100}%`,
    height: `${(safePieceSize.value / safeBgHeight.value) * 100}%`
  }
})

const knobStyle = computed(() => ({
  left: `${TRACK_INSET + knobX.value}px`
}))

const fillStyle = computed(() => {
  if (knobX.value <= 0) {
    return { width: '0px' }
  }
  if (maxKnobX.value > 0 && knobX.value >= maxKnobX.value) {
    return { width: '100%' }
  }
  const width = Math.min(trackWidth.value || Number.MAX_SAFE_INTEGER, TRACK_INSET + knobX.value + KNOB_WIDTH)
  return { width: `${width}px` }
})

function reset() {
  knobX.value = 0
  dragging.value = false
  moved.value = false
  activePointerId.value = null
}

function measureTrack() {
  const el = trackRef.value
  if (!el) {
    return
  }
  const rect = typeof el.getBoundingClientRect === 'function' ? el.getBoundingClientRect() : null
  const width = rect && rect.width ? rect.width : el.clientWidth || 0
  trackWidth.value = width
}

function handlePointerDown(event) {
  if (!isReady.value || dragging.value) {
    return
  }
  if (event.pointerType === 'mouse' && event.button !== 0) {
    return
  }
  measureTrack()
  dragging.value = true
  moved.value = false
  dragStartX = event.clientX
  dragStartKnobX = knobX.value
  activePointerId.value = event.pointerId ?? 0
  bindWindowDrag()
  const target = knobRef.value || event.currentTarget
  if (target?.setPointerCapture && event.pointerId !== undefined) {
    try {
      target.setPointerCapture(event.pointerId)
    } catch {
      // 部分浏览器或合成事件不支持指针捕获，由 window 监听兜底
    }
  }
  event.preventDefault?.()
}

function bindWindowDrag() {
  window.addEventListener('pointermove', handlePointerMove)
  window.addEventListener('pointerup', handlePointerUp)
  window.addEventListener('pointercancel', handlePointerCancel)
}

function unbindWindowDrag() {
  window.removeEventListener('pointermove', handlePointerMove)
  window.removeEventListener('pointerup', handlePointerUp)
  window.removeEventListener('pointercancel', handlePointerCancel)
}

function handlePointerMove(event) {
  if (!dragging.value) {
    return
  }
  if (event.pointerId !== undefined && event.pointerId !== activePointerId.value) {
    return
  }
  const delta = event.clientX - dragStartX
  const next = clamp(dragStartKnobX + delta, 0, maxKnobX.value)
  if (next !== knobX.value || delta !== 0) {
    moved.value = true
  }
  knobX.value = next
}

function releaseCapture(pointerId) {
  const target = knobRef.value
  if (
    target?.releasePointerCapture &&
    pointerId !== undefined &&
    (typeof target.hasPointerCapture !== 'function' || target.hasPointerCapture(pointerId))
  ) {
    try {
      target.releasePointerCapture(pointerId)
    } catch {
      // 指针捕获已释放或不存在时忽略
    }
  }
}

function handlePointerUp(event) {
  if (!dragging.value) {
    return
  }
  unbindWindowDrag()
  releaseCapture(event.pointerId)
  dragging.value = false
  activePointerId.value = null
  if (moved.value) {
    emit('confirm', calcCaptchaX(knobX.value, maxKnobX.value, maxPieceX.value))
  }
}

function handlePointerCancel(event) {
  if (!dragging.value) {
    return
  }
  unbindWindowDrag()
  releaseCapture(event.pointerId)
  reset()
}

function handleRefresh() {
  if (props.loading) {
    return
  }
  emit('refresh')
}

watch(
  () => props.captchaKey,
  () => {
    reset()
  }
)

watch([bgSrc, pieceSrc], () => {
  loadFailed.value = false
})

watch(maxKnobX, (max) => {
  if (knobX.value > max) {
    knobX.value = max
  }
})

onMounted(() => {
  measureTrack()
  window.addEventListener('resize', measureTrack)
  if (typeof ResizeObserver !== 'undefined' && trackRef.value) {
    resizeObserver = new ResizeObserver(measureTrack)
    resizeObserver.observe(trackRef.value)
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', measureTrack)
  unbindWindowDrag()
  resizeObserver?.disconnect()
  resizeObserver = null
})

defineExpose({ reset })
</script>

<template>
  <div class="slider-captcha">
    <div class="slider-captcha__stage" :style="stageStyle">
      <img
        v-if="bgSrc && !loadFailed"
        class="slider-captcha__bg"
        :src="bgSrc"
        alt="滑块验证码背景"
        draggable="false"
        @error="loadFailed = true"
      />
      <img
        v-if="pieceSrc && !loadFailed"
        class="slider-captcha__piece"
        :src="pieceSrc"
        alt="拼图块"
        draggable="false"
        :style="pieceStyle"
        @error="loadFailed = true"
      />
      <div v-if="loading" class="slider-captcha__mask">验证码加载中...</div>
      <button
        v-else-if="showError"
        type="button"
        class="slider-captcha__mask slider-captcha__retry"
        @click="handleRefresh"
      >
        验证码加载失败，点击重试
      </button>
      <button
        v-if="!loading && !showError"
        type="button"
        class="slider-captcha__refresh"
        title="换一张"
        @click="handleRefresh"
      >
        换一张
      </button>
    </div>
    <div ref="trackRef" class="slider-captcha__track" :class="{ 'is-dragging': dragging }">
      <div class="slider-captcha__fill" :style="fillStyle" />
      <svg
        class="slider-captcha__icon slider-captcha__icon--left"
        viewBox="0 0 100 100"
        preserveAspectRatio="xMidYMid meet"
        aria-hidden="true"
      >
        <path
          d="M30,46V38a20,20,0,0,1,40,0v8a8,8,0,0,1,8,8V74a8,8,0,0,1-8,8H30a8,8,0,0,1-8-8V54A8,8,0,0,1,30,46Zm32-8v8H38V38a12,12,0,0,1,24,0Z"
          fill-rule="evenodd"
        />
      </svg>
      <svg
        class="slider-captcha__icon slider-captcha__icon--right"
        viewBox="0 0 100 100"
        preserveAspectRatio="xMidYMid meet"
        aria-hidden="true"
      >
        <path
          d="M50,18A19.9,19.9,0,0,0,30,38v8a8,8,0,0,0-8,8V74a8,8,0,0,0,8,8H70a8,8,0,0,0,8-8V54a8,8,0,0,0-8-8H38V38a12,12,0,0,1,23.6-3,4,4,0,1,0,7.8-2A20.1,20.1,0,0,0,50,18Z"
        />
      </svg>
      <span v-if="isReady && knobX <= 0" class="slider-captcha__hint">向右拖动滑块完成拼图</span>
      <button
        ref="knobRef"
        type="button"
        class="slider-captcha__knob"
        :style="knobStyle"
        :disabled="!isReady"
        aria-label="拖动滑块完成拼图"
        @pointerdown="handlePointerDown"
      />
    </div>
  </div>
</template>

<style scoped>
.slider-captcha {
  width: 100%;
}

.slider-captcha__stage {
  position: relative;
  width: 100%;
  overflow: hidden;
  user-select: none;
  background: #f1f5f9;
  border-radius: var(--sl-radius-md);
  box-shadow: inset 0 0 0 1px var(--sl-color-border);
}

.slider-captcha__bg,
.slider-captcha__piece {
  pointer-events: none;
  user-select: none;
  -webkit-user-drag: none;
}

.slider-captcha__bg {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: fill;
}

.slider-captcha__piece {
  position: absolute;
  max-width: none;
  filter: drop-shadow(0 2px 4px rgba(15, 23, 42, 0.28));
}

.slider-captcha__mask {
  position: absolute;
  inset: 0;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  padding: 0 16px;
  font-size: 13px;
  color: var(--sl-color-text-secondary);
  text-align: center;
  background: rgba(248, 250, 252, 0.88);
}

.slider-captcha__retry {
  border: 0;
  cursor: pointer;
}

.slider-captcha__refresh {
  position: absolute;
  top: 8px;
  right: 8px;
  z-index: 2;
  padding: 2px 8px;
  font-size: 12px;
  color: #ffffff;
  cursor: pointer;
  background: rgba(15, 23, 42, 0.45);
  border: 0;
  border-radius: 999px;
}

.slider-captcha__refresh:hover {
  background: rgba(15, 23, 42, 0.62);
}

.slider-captcha__track {
  position: relative;
  width: 100%;
  height: 48px;
  margin-top: 12px;
  overflow: hidden;
  touch-action: none;
  user-select: none;
  background-color: #fb7185;
  border-radius: 9999px;
  box-shadow:
    0 4px 6px -1px rgba(0, 0, 0, 0.1),
    0 2px 4px -2px rgba(0, 0, 0, 0.1);
}

.slider-captcha__fill {
  position: absolute;
  inset: 0 auto 0 0;
  z-index: 0;
  pointer-events: none;
  background-color: #10b981;
  border-radius: 9999px;
  transition: width 0.15s ease;
}

.slider-captcha__track.is-dragging .slider-captcha__fill {
  transition: none;
}

.slider-captcha__icon {
  position: absolute;
  top: 4px;
  z-index: 1;
  width: 40px;
  height: 40px;
  pointer-events: none;
  fill: #111827;
}

.slider-captcha__icon--left {
  left: 4px;
}

.slider-captcha__icon--right {
  right: 4px;
}

.slider-captcha__hint {
  position: absolute;
  inset: 0;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0 52px;
  font-size: 13px;
  font-weight: 500;
  line-height: 1.2;
  color: rgba(17, 24, 39, 0.68);
  text-align: center;
  pointer-events: none;
  white-space: nowrap;
}

.slider-captcha__knob {
  position: absolute;
  top: 4px;
  left: 4px;
  z-index: 2;
  width: 40px;
  height: 40px;
  padding: 0;
  cursor: grab;
  touch-action: none;
  user-select: none;
  background-color: #f9fafb;
  border: 0;
  border-radius: 9999px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.12);
  transition: transform 0.2s ease;
}

.slider-captcha__track:not(.is-dragging) .slider-captcha__knob {
  transition:
    left 0.3s ease,
    transform 0.2s ease;
}

.slider-captcha__track:hover .slider-captcha__knob:not(:disabled) {
  transform: scale(0.95);
}

.slider-captcha__track.is-dragging .slider-captcha__knob {
  cursor: grabbing;
  transform: scale(0.95);
}

.slider-captcha__knob:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

@media (max-width: 360px) {
  .slider-captcha__hint {
    font-size: 12px;
    padding: 0 46px;
  }
}
</style>

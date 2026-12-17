<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/base/BaseTable.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import { fetchAdminRoutes, saveCheckpoint, saveRunRoute } from '@/api/run'
import { toList } from '@/utils/data'
import { isLatitude, isLongitude } from '@/utils/validate'

defineOptions({ name: 'RouteCheckpointView' })

const routes = ref([])
const loading = ref(false)
const selectedRouteId = ref(null)

const routeVisible = ref(false)
const routeSaving = ref(false)
const routeFormRef = ref()
const routeForm = reactive({ id: null, name: '', distanceM: 2000, status: 1 })

const checkpointVisible = ref(false)
const checkpointSaving = ref(false)
const checkpointFormRef = ref()
const checkpointForm = reactive({ id: null, seq: 1, name: '', longitude: null, latitude: null })

const routeRules = {
  name: [{ required: true, message: '请输入路线名称', trigger: 'blur' }]
}

const checkpointRules = {
  name: [{ required: true, message: '请输入打卡点名称', trigger: 'blur' }],
  seq: [{ required: true, message: '请输入顺序号', trigger: 'blur' }],
  longitude: [
    { required: true, message: '请输入经度', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (!isLongitude(value)) {
          callback(new Error('经度范围 -180 ~ 180'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  latitude: [
    { required: true, message: '请输入纬度', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (!isLatitude(value)) {
          callback(new Error('纬度范围 -90 ~ 90'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

const selectedRoute = computed(
  () => routes.value.find((item) => Number(item.id) === Number(selectedRouteId.value)) || null
)

const checkpoints = computed(() => {
  const route = selectedRoute.value
  if (!route) {
    return []
  }
  const list = route.checkpoints || route.checkpointList || []
  return Array.isArray(list) ? [...list].sort((a, b) => Number(a.seq) - Number(b.seq)) : []
})

async function loadRoutes() {
  loading.value = true
  try {
    routes.value = toList(await fetchAdminRoutes({}))
    if (!selectedRouteId.value && routes.value.length > 0) {
      selectedRouteId.value = routes.value[0].id
    }
  } catch {
    routes.value = []
  } finally {
    loading.value = false
  }
}

function openRouteCreate() {
  Object.assign(routeForm, { id: null, name: '', distanceM: 2000, status: 1 })
  routeVisible.value = true
}

function openRouteEdit(row) {
  Object.assign(routeForm, {
    id: row.id,
    name: row.name || '',
    distanceM: Number(row.distanceM ?? 2000),
    status: Number(row.status ?? 1)
  })
  routeVisible.value = true
}

async function submitRoute() {
  if (!routeFormRef.value) {
    return
  }
  const valid = await routeFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  routeSaving.value = true
  try {
    await saveRunRoute({ ...routeForm })
    ElMessage.success(routeForm.id ? '路线已更新' : '路线已创建')
    routeVisible.value = false
    await loadRoutes()
  } finally {
    routeSaving.value = false
  }
}

function nextSeq() {
  if (checkpoints.value.length === 0) {
    return 1
  }
  return Math.max(...checkpoints.value.map((item) => Number(item.seq) || 0)) + 1
}

function openCheckpointCreate() {
  if (!selectedRouteId.value) {
    ElMessage.warning('请先选择路线')
    return
  }
  Object.assign(checkpointForm, {
    id: null,
    seq: nextSeq(),
    name: '',
    longitude: null,
    latitude: null
  })
  checkpointVisible.value = true
}

function openCheckpointEdit(row) {
  Object.assign(checkpointForm, {
    id: row.id,
    seq: Number(row.seq ?? 1),
    name: row.name || '',
    longitude: row.longitude !== null && row.longitude !== undefined ? Number(row.longitude) : null,
    latitude: row.latitude !== null && row.latitude !== undefined ? Number(row.latitude) : null
  })
  checkpointVisible.value = true
}

async function submitCheckpoint() {
  if (!checkpointFormRef.value) {
    return
  }
  const valid = await checkpointFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  checkpointSaving.value = true
  try {
    await saveCheckpoint({
      ...checkpointForm,
      routeId: Number(selectedRouteId.value)
    })
    ElMessage.success(checkpointForm.id ? '打卡点已更新' : '打卡点已创建')
    checkpointVisible.value = false
    await loadRoutes()
  } finally {
    checkpointSaving.value = false
  }
}

watch(selectedRouteId, () => {
  // 切换路线后无需额外请求：路线列表内已包含打卡点
})

onMounted(loadRoutes)
</script>

<template>
  <section class="page">
    <div class="page-header">
      <h2 class="page-title">打卡点与路线管理</h2>
      <el-button type="primary" @click="openRouteCreate">新增路线</el-button>
    </div>
    <el-row :gutter="16">
      <el-col :xs="24" :lg="11">
        <el-card shadow="never">
          <template #header>路线列表</template>
          <BaseTable :data="routes" :loading="loading" empty-text="暂无路线">
            <el-table-column prop="name" label="路线名称" min-width="120" />
            <el-table-column label="里程(km)" width="100" align="right">
              <template #default="{ row }">
                {{ (Number(row.distanceM ?? 0) / 1000).toFixed(2) }}
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <StatusTag type="routeStatus" :value="row.status" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="160" align="center">
              <template #default="{ row }">
                <el-button
                  size="small"
                  :type="Number(selectedRouteId) === Number(row.id) ? 'primary' : 'default'"
                  @click="selectedRouteId = row.id"
                >
                  打卡点
                </el-button>
                <el-button size="small" type="primary" plain @click="openRouteEdit(row)">
                  编辑
                </el-button>
              </template>
            </el-table-column>
          </BaseTable>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="13">
        <el-card shadow="never">
          <template #header>
            <div class="page-toolbar" style="justify-content: space-between">
              <span>打卡点{{ selectedRoute ? `（${selectedRoute.name}）` : '' }}</span>
              <el-button type="primary" size="small" @click="openCheckpointCreate">
                新增打卡点
              </el-button>
            </div>
          </template>
          <BaseTable :data="checkpoints" empty-text="该路线暂无打卡点">
            <el-table-column prop="seq" label="顺序" width="70" align="center" />
            <el-table-column prop="name" label="名称" min-width="120" />
            <el-table-column prop="longitude" label="经度" width="110" />
            <el-table-column prop="latitude" label="纬度" width="110" />
            <el-table-column label="操作" width="90" align="center">
              <template #default="{ row }">
                <el-button size="small" type="primary" plain @click="openCheckpointEdit(row)">
                  编辑
                </el-button>
              </template>
            </el-table-column>
          </BaseTable>
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="routeVisible" :title="routeForm.id ? '编辑路线' : '新增路线'" width="460px">
      <el-form ref="routeFormRef" :model="routeForm" :rules="routeRules" label-width="100px">
        <el-form-item label="路线名称" prop="name">
          <el-input v-model="routeForm.name" placeholder="如：校园环线" />
        </el-form-item>
        <el-form-item label="里程(米)">
          <el-input-number v-model="routeForm.distanceM" :min="0" :step="500" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="routeForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="routeVisible = false">取消</el-button>
        <el-button type="primary" :loading="routeSaving" @click="submitRoute">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="checkpointVisible"
      :title="checkpointForm.id ? '编辑打卡点' : '新增打卡点'"
      width="480px"
    >
      <el-form
        ref="checkpointFormRef"
        :model="checkpointForm"
        :rules="checkpointRules"
        label-width="90px"
      >
        <el-form-item label="顺序号" prop="seq">
          <el-input-number v-model="checkpointForm.seq" :min="1" />
        </el-form-item>
        <el-form-item label="名称" prop="name">
          <el-input v-model="checkpointForm.name" placeholder="打卡点名称" />
        </el-form-item>
        <el-form-item label="经度" prop="longitude">
          <el-input-number
            v-model="checkpointForm.longitude"
            :min="-180"
            :max="180"
            :precision="6"
            :step="0.0001"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="纬度" prop="latitude">
          <el-input-number
            v-model="checkpointForm.latitude"
            :min="-90"
            :max="90"
            :precision="6"
            :step="0.0001"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="checkpointVisible = false">取消</el-button>
        <el-button type="primary" :loading="checkpointSaving" @click="submitCheckpoint">
          保存
        </el-button>
      </template>
    </el-dialog>
  </section>
</template>

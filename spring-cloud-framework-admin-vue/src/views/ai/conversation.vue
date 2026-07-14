<template>
  <div>
    <div class="search-bar">
      <el-input v-model="searchForm.title" placeholder="对话标题" clearable style="width: 200px;" />
      <el-input v-model="searchForm.userId" placeholder="用户ID" clearable style="width: 120px;" />
      <el-date-picker
        v-model="searchForm.dateRange"
        type="daterange"
        range-separator="至"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        value-format="YYYY-MM-DD"
        style="width: 260px;"
      />
      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <div class="table-card">
      <div class="table-header">
        <h3>AI 对话日志</h3>
      </div>
      <el-table :data="tableData" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="title" label="对话标题" width="180" show-overflow-tooltip />
        <el-table-column prop="userId" label="用户ID" width="80" />
        <el-table-column label="模型" width="120" prop="modelName" />
        <el-table-column label="Token 消耗" width="110" prop="totalTokens" />
        <el-table-column prop="createTime" label="对话时间" width="170" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" link @click="handleView(row)">查看详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div style="display: flex; justify-content: flex-end; margin-top: 16px;">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @change="fetchData"
        />
      </div>
    </div>

    <!-- 对话详情弹窗 -->
    <el-dialog v-model="detailVisible" title="对话详情" width="700px">
      <div v-if="currentConversation">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="对话ID">{{ currentConversation.id }}</el-descriptions-item>
          <el-descriptions-item label="用户ID">{{ currentConversation.userId }}</el-descriptions-item>
          <el-descriptions-item label="模型">{{ currentConversation.modelName }}</el-descriptions-item>
          <el-descriptions-item label="Token 消耗">{{ currentConversation.totalTokens }}</el-descriptions-item>
          <el-descriptions-item label="对话时间" :span="2">{{ currentConversation.createTime }}</el-descriptions-item>
        </el-descriptions>
        <el-divider />
        <h4 style="margin-bottom: 8px;">对话内容</h4>
        <div style="max-height: 400px; overflow-y: auto;">
          <div
            v-for="(msg, idx) in (currentConversation.messages || [])"
            :key="idx"
            style="margin-bottom: 16px;"
          >
            <p style="font-size: 12px; color: #909399; margin-bottom: 4px;">
              {{ msg.role === 'user' ? '👤 用户' : '🤖 AI' }}
            </p>
            <div
              :style="{
                padding: '12px',
                borderRadius: '8px',
                background: msg.role === 'user' ? '#f0f2f5' : '#ecf5ff',
                whiteSpace: 'pre-wrap',
                fontSize: '14px',
                lineHeight: '1.6'
              }"
            >
              {{ msg.content }}
            </div>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import http from '@/utils/http'

const loading = ref(false)
const tableData = ref([])
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref(0)
const searchForm = reactive({ title: '', userId: '', dateRange: null })

const detailVisible = ref(false)
const currentConversation = ref(null)

async function fetchData() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (searchForm.title) params.title = searchForm.title
    if (searchForm.userId) params.userId = searchForm.userId
    if (searchForm.dateRange) {
      params.startDate = searchForm.dateRange[0]
      params.endDate = searchForm.dateRange[1]
    }
    const res = await http.get('/ai/conversation/page', { params })
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (e) { /* ignore */ }
  finally { loading.value = false }
}

function handleSearch() { pageNum.value = 1; fetchData() }
function handleReset() {
  searchForm.title = ''; searchForm.userId = ''; searchForm.dateRange = null
  handleSearch()
}

async function handleView(row) {
  try {
    const res = await http.get(`/ai/conversation/${row.id}`)
    currentConversation.value = res.data || row
    detailVisible.value = true
  } catch (e) {
    // 如果接口不存在，直接显示列表数据
    currentConversation.value = row
    detailVisible.value = true
  }
}

onMounted(() => fetchData())
</script>

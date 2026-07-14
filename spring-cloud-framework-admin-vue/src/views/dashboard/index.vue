<template>
  <div>
    <div class="dashboard-cards">
      <div class="dashboard-card">
        <div class="icon-box" style="background: linear-gradient(135deg, #667eea, #764ba2);">
          <el-icon :size="28"><User /></el-icon>
        </div>
        <div class="card-info">
          <h3>{{ stats.userCount }}</h3>
          <p>用户总数</p>
        </div>
      </div>
      <div class="dashboard-card">
        <div class="icon-box" style="background: linear-gradient(135deg, #f093fb, #f5576c);">
          <el-icon :size="28"><Goods /></el-icon>
        </div>
        <div class="card-info">
          <h3>{{ stats.goodsCount }}</h3>
          <p>商品总数</p>
        </div>
      </div>
      <div class="dashboard-card">
        <div class="icon-box" style="background: linear-gradient(135deg, #4facfe, #00f2fe);">
          <el-icon :size="28"><Tickets /></el-icon>
        </div>
        <div class="card-info">
          <h3>{{ stats.orderCount }}</h3>
          <p>订单总数</p>
        </div>
      </div>
      <div class="dashboard-card">
        <div class="icon-box" style="background: linear-gradient(135deg, #43e97b, #38f9d7);">
          <el-icon :size="28"><ChatDotRound /></el-icon>
        </div>
        <div class="card-info">
          <h3>{{ stats.aiConversationCount }}</h3>
          <p>AI 对话次数</p>
        </div>
      </div>
    </div>

    <el-row :gutter="20">
      <el-col :span="12">
        <div class="table-card">
          <h3 style="margin-bottom: 16px;">最近订单</h3>
          <el-table :data="recentOrders" style="width: 100%;" size="small">
            <el-table-column prop="orderNo" label="订单编号" width="180" />
            <el-table-column prop="goodsName" label="商品" />
            <el-table-column prop="totalAmount" label="金额" width="100" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="orderStatusType(row.orderStatus)" size="small">
                  {{ orderStatusText(row.orderStatus) }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-col>
      <el-col :span="12">
        <div class="table-card">
          <h3 style="margin-bottom: 16px;">AI 对话概览</h3>
          <el-empty v-if="aiConversations.length === 0" description="暂无 AI 对话记录" />
          <el-timeline v-else>
            <el-timeline-item
              v-for="item in aiConversations"
              :key="item.id"
              :timestamp="item.createTime"
              placement="top"
            >
              {{ item.title || 'AI 对话' }}
            </el-timeline-item>
          </el-timeline>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import http from '@/utils/http'

const stats = reactive({
  userCount: 0,
  goodsCount: 0,
  orderCount: 0,
  aiConversationCount: 0
})

const recentOrders = ref([])
const aiConversations = ref([])

const orderStatusMap = { 0: '待支付', 1: '已支付', 2: '已发货', 3: '已完成', 4: '已取消' }
const orderStatusTypeMap = { 0: 'warning', 1: 'success', 2: 'primary', 3: 'success', 4: 'info' }

function orderStatusText(status) { return orderStatusMap[status] || '未知' }
function orderStatusType(status) { return orderStatusTypeMap[status] || 'info' }

onMounted(async () => {
  try {
    const [userRes, goodsRes, orderRes] = await Promise.allSettled([
      http.get('/user/page?pageNum=1&pageSize=1'),
      http.get('/goods/page?pageNum=1&pageSize=1'),
      http.get('/order/page?pageNum=1&pageSize=5')
    ])
    if (userRes.status === 'fulfilled') stats.userCount = userRes.value.data?.total || 0
    if (goodsRes.status === 'fulfilled') stats.goodsCount = goodsRes.value.data?.total || 0
    if (orderRes.status === 'fulfilled') {
      const orderData = orderRes.value.data
      stats.orderCount = orderData?.total || 0
      recentOrders.value = orderData?.records || []
    }
  } catch (e) {
    // 仪表盘数据加载失败不影响使用
  }
})
</script>

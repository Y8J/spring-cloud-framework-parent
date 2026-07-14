<template>
  <div>
    <div class="search-bar">
      <el-input v-model="searchForm.orderNo" placeholder="订单编号" clearable style="width: 200px;" />
      <el-select v-model="searchForm.orderStatus" placeholder="订单状态" clearable style="width: 130px;">
        <el-option label="待支付" :value="0" />
        <el-option label="已支付" :value="1" />
        <el-option label="已发货" :value="2" />
        <el-option label="已完成" :value="3" />
        <el-option label="已取消" :value="4" />
      </el-select>
      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <div class="table-card">
      <div class="table-header">
        <h3>订单列表</h3>
      </div>
      <el-table :data="tableData" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="orderNo" label="订单编号" width="200" />
        <el-table-column prop="goodsName" label="商品名称" min-width="150" />
        <el-table-column prop="quantity" label="数量" width="60" />
        <el-table-column prop="unitPrice" label="单价" width="90">
          <template #default="{ row }">¥{{ row.unitPrice }}</template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="总金额" width="100">
          <template #default="{ row }">¥{{ row.totalAmount }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="orderStatusTag(row.orderStatus)" size="small">
              {{ orderStatusMap[row.orderStatus] || '未知' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.orderStatus === 0" type="success" size="small" link @click="handlePay(row)">
              支付
            </el-button>
            <el-button v-if="row.orderStatus === 1" type="primary" size="small" link @click="handleDeliver(row)">
              发货
            </el-button>
            <el-button v-if="row.orderStatus === 2" type="success" size="small" link @click="handleComplete(row)">
              完成
            </el-button>
            <el-button v-if="row.orderStatus === 0" type="danger" size="small" link @click="handleCancel(row)">
              取消
            </el-button>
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Search, Refresh } from '@element-plus/icons-vue'
import http from '@/utils/http'
import { ElMessage, ElMessageBox } from 'element-plus'

const loading = ref(false)
const tableData = ref([])
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref(0)
const searchForm = reactive({ orderNo: '', orderStatus: null })

const orderStatusMap = { 0: '待支付', 1: '已支付', 2: '已发货', 3: '已完成', 4: '已取消' }
function orderStatusTag(status) {
  const map = { 0: 'warning', 1: 'success', 2: 'primary', 3: 'success', 4: 'info' }
  return map[status] || 'info'
}

async function fetchData() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (searchForm.orderNo) params.orderNo = searchForm.orderNo
    if (searchForm.orderStatus !== null && searchForm.orderStatus !== '') params.orderStatus = searchForm.orderStatus
    const res = await http.get('/order/page', { params })
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (e) { /* ignore */ }
  finally { loading.value = false }
}

function handleSearch() { pageNum.value = 1; fetchData() }
function handleReset() { searchForm.orderNo = ''; searchForm.orderStatus = null; handleSearch() }

async function handlePay(row) {
  try { await ElMessageBox.confirm(`确认支付订单 ${row.orderNo}？`, '确认支付') } catch { return }
  try {
    await http.put(`/order/${row.id}/pay`)
    ElMessage.success('支付成功')
    fetchData()
  } catch (e) { /* ignore */ }
}

async function handleDeliver(row) {
  try { await ElMessageBox.confirm(`确认订单 ${row.orderNo} 已发货？`, '确认发货') } catch { return }
  try {
    await http.put(`/order/${row.id}/deliver`)
    ElMessage.success('发货成功')
    fetchData()
  } catch (e) { /* ignore */ }
}

async function handleComplete(row) {
  try { await ElMessageBox.confirm(`确认完成订单 ${row.orderNo}？`, '确认完成') } catch { return }
  try {
    await http.put(`/order/${row.id}/complete`)
    ElMessage.success('订单已完成')
    fetchData()
  } catch (e) { /* ignore */ }
}

async function handleCancel(row) {
  try { await ElMessageBox.confirm(`确定取消订单 ${row.orderNo}？`, '确认取消', { type: 'warning' }) } catch { return }
  try {
    await http.put(`/order/${row.id}/cancel`)
    ElMessage.success('订单已取消')
    fetchData()
  } catch (e) { /* ignore */ }
}

onMounted(() => fetchData())
</script>

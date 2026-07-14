<template>
  <div>
    <div class="search-bar">
      <el-input v-model="searchForm.templateName" placeholder="模板名称" clearable style="width: 200px;" />
      <el-select v-model="searchForm.templateType" placeholder="模板类型" clearable style="width: 130px;">
        <el-option label="对话" value="chat" />
        <el-option label="文本生成" value="text" />
        <el-option label="代码" value="code" />
      </el-select>
      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <div class="table-card">
      <div class="table-header">
        <h3>AI 提示词模板</h3>
        <el-button type="primary" :icon="Plus" @click="handleAdd">新增模板</el-button>
      </div>
      <el-table :data="tableData" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="templateName" label="模板名称" width="160" />
        <el-table-column label="模板类型" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ row.templateType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="promptContent" label="提示词内容" show-overflow-tooltip min-width="300" />
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
            <el-button type="danger" size="small" link @click="handleDelete(row)">删除</el-button>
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

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="600px">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="100px">
        <el-form-item label="模板名称" prop="templateName">
          <el-input v-model="form.templateName" placeholder="请输入模板名称" />
        </el-form-item>
        <el-form-item label="模板类型" prop="templateType">
          <el-select v-model="form.templateType" placeholder="请选择" style="width: 100%;">
            <el-option label="对话" value="chat" />
            <el-option label="文本生成" value="text" />
            <el-option label="代码" value="code" />
          </el-select>
        </el-form-item>
        <el-form-item label="提示词内容" prop="promptContent">
          <el-input
            v-model="form.promptContent"
            type="textarea"
            :rows="6"
            placeholder="请输入 AI 提示词内容，支持 {变量} 占位符"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import http from '@/utils/http'
import { ElMessage, ElMessageBox } from 'element-plus'

const loading = ref(false)
const tableData = ref([])
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref(0)
const searchForm = reactive({ templateName: '', templateType: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('新增模板')
const isEdit = ref(false)
const submitLoading = ref(false)
const formRef = ref(null)
const form = reactive({
  id: null, templateName: '', templateType: 'chat', promptContent: '', status: 1
})

const formRules = {
  templateName: [{ required: true, message: '请输入模板名称', trigger: 'blur' }],
  templateType: [{ required: true, message: '请选择模板类型', trigger: 'change' }],
  promptContent: [{ required: true, message: '请输入提示词内容', trigger: 'blur' }]
}

async function fetchData() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (searchForm.templateName) params.templateName = searchForm.templateName
    if (searchForm.templateType) params.templateType = searchForm.templateType
    const res = await http.get('/ai/template/page', { params })
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (e) { /* ignore */ }
  finally { loading.value = false }
}

function handleSearch() { pageNum.value = 1; fetchData() }
function handleReset() { searchForm.templateName = ''; searchForm.templateType = ''; handleSearch() }

function handleAdd() {
  isEdit.value = false
  dialogTitle.value = '新增模板'
  Object.assign(form, { id: null, templateName: '', templateType: 'chat', promptContent: '', status: 1 })
  dialogVisible.value = true
}

function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑模板'
  Object.assign(form, row)
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitLoading.value = true
  try {
    if (isEdit.value) {
      await http.put(`/ai/template/${form.id}`, form)
      ElMessage.success('更新成功')
    } else {
      await http.post('/ai/template', form)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchData()
  } catch (e) { /* ignore */ }
  finally { submitLoading.value = false }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定要删除模板「${row.templateName}」吗？`, '警告', { type: 'warning' })
  } catch { return }
  try {
    await http.delete(`/ai/template/${row.id}`)
    ElMessage.success('删除成功')
    fetchData()
  } catch (e) { /* ignore */ }
}

onMounted(() => fetchData())
</script>

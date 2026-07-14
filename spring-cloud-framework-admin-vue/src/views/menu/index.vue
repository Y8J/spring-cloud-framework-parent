<template>
  <div>
    <div class="table-card">
      <div class="table-header">
        <h3>菜单管理</h3>
        <el-button type="primary" :icon="Plus" @click="handleAdd(null)">新增根菜单</el-button>
      </div>
      <el-table :data="treeData" v-loading="loading" border stripe row-key="id" default-expand-all>
        <el-table-column prop="name" label="菜单名称" min-width="180" />
        <el-table-column prop="path" label="路由路径" width="180" />
        <el-table-column prop="perms" label="权限标识" width="180" />
        <el-table-column label="类型" width="80">
          <template #default="{ row }">
            <el-tag :type="row.type === 0 ? '' : row.type === 1 ? 'success' : 'warning'" size="small">
              {{ { 0: '目录', 1: '菜单', 2: '按钮' }[row.type] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="排序" width="60" prop="sortOrder" />
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" link @click="handleAdd(row)">新增子菜单</el-button>
            <el-button type="warning" size="small" link @click="handleEdit(row)">编辑</el-button>
            <el-button type="danger" size="small" link @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="550px">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="100px">
        <el-form-item label="上级菜单">
          <el-input :model-value="parentName" disabled />
        </el-form-item>
        <el-form-item label="菜单类型" prop="type">
          <el-radio-group v-model="form.type">
            <el-radio :value="0">目录</el-radio>
            <el-radio :value="1">菜单</el-radio>
            <el-radio :value="2">按钮</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="菜单名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入菜单名称" />
        </el-form-item>
        <el-form-item v-if="form.type !== 2" label="路由路径" prop="path">
          <el-input v-model="form.path" placeholder="如 /user" />
        </el-form-item>
        <el-form-item v-if="form.type !== 2" label="图标">
          <el-input v-model="form.icon" placeholder="Element Plus 图标名" />
        </el-form-item>
        <el-form-item label="权限标识" prop="perms">
          <el-input v-model="form.perms" placeholder="如 user:list" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="999" />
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
import { Plus } from '@element-plus/icons-vue'
import http from '@/utils/http'
import { ElMessage, ElMessageBox } from 'element-plus'

const loading = ref(false)
const treeData = ref([])

const dialogVisible = ref(false)
const dialogTitle = ref('新增菜单')
const isEdit = ref(false)
const submitLoading = ref(false)
const formRef = ref(null)
const parentName = ref('根目录')
const form = reactive({
  id: null,
  parentId: 0,
  type: 0,
  name: '',
  path: '',
  icon: '',
  perms: '',
  sortOrder: 0
})

const formRules = {
  name: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }]
}

async function fetchTree() {
  loading.value = true
  try {
    const res = await http.get('/menu/tree')
    treeData.value = res.data || []
  } catch (e) { /* ignore */ }
  finally { loading.value = false }
}

function handleAdd(parent) {
  isEdit.value = false
  dialogTitle.value = parent ? `新增子菜单（父：${parent.name}）` : '新增根菜单'
  parentName.value = parent ? parent.name : '根目录'
  form.parentId = parent ? parent.id : 0
  Object.assign(form, { id: null, type: 0, name: '', path: '', icon: '', perms: '', sortOrder: 0 })
  dialogVisible.value = true
}

function handleEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑菜单'
  parentName.value = row.parentId === 0 ? '根目录' : `上级 ID: ${row.parentId}`
  Object.assign(form, row)
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitLoading.value = true
  try {
    if (isEdit.value) {
      await http.put(`/menu/${form.id}`, form)
      ElMessage.success('更新成功')
    } else {
      await http.post('/menu', form)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchTree()
  } catch (e) { /* ignore */ }
  finally { submitLoading.value = false }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定要删除菜单「${row.name}」吗？子菜单将一并删除。`, '警告', { type: 'warning' })
  } catch { return }
  try {
    await http.delete(`/menu/${row.id}`)
    ElMessage.success('删除成功')
    fetchTree()
  } catch (e) { /* ignore */ }
}

onMounted(() => fetchTree())
</script>

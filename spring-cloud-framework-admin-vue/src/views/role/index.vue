<template>
  <div>
    <div class="search-bar">
      <el-input v-model="searchForm.roleName" placeholder="角色名称" clearable style="width: 200px;" />
      <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <div class="table-card">
      <div class="table-header">
        <h3>角色列表</h3>
        <el-button type="primary" :icon="Plus" @click="handleAdd">新增角色</el-button>
      </div>
      <el-table :data="tableData" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="roleName" label="角色名称" width="150" />
        <el-table-column prop="roleCode" label="角色编码" width="150" />
        <el-table-column prop="description" label="描述" />
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
            <el-button type="warning" size="small" link @click="handleAssignPerm(row)">分配权限</el-button>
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
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="500px">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="80px">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" placeholder="请输入角色名称" />
        </el-form-item>
        <el-form-item label="角色编码" prop="roleCode">
          <el-input v-model="form.roleCode" :disabled="isEdit" placeholder="请输入角色编码" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" placeholder="请输入角色描述" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 分配权限弹窗 -->
    <el-dialog v-model="permDialogVisible" title="分配权限" width="450px">
      <el-tree
        ref="treeRef"
        :data="menuTree"
        show-checkbox
        node-key="id"
        :props="{ label: 'menuName', children: 'children' }"
        default-expand-all
      />
      <template #footer>
        <el-button @click="permDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSavePerm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick } from 'vue'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import http from '@/utils/http'
import { ElMessage, ElMessageBox } from 'element-plus'

const loading = ref(false)
const tableData = ref([])
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref(0)
const searchForm = reactive({ roleName: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('新增角色')
const isEdit = ref(false)
const submitLoading = ref(false)
const formRef = ref(null)
const form = reactive({ id: null, roleName: '', roleCode: '', description: '' })
const formRules = {
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }]
}

// 权限分配
const permDialogVisible = ref(false)
const treeRef = ref(null)
const menuTree = ref([])
const currentRoleId = ref(null)

async function fetchData() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (searchForm.roleName) params.roleName = searchForm.roleName
    const res = await http.get('/role/page', { params })
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (e) { /* ignore */ }
  finally { loading.value = false }
}

function handleSearch() { pageNum.value = 1; fetchData() }
function handleReset() { searchForm.roleName = ''; handleSearch() }

function handleAdd() {
  Object.assign(form, { id: null, roleName: '', roleCode: '', description: '' })
  isEdit.value = false
  dialogTitle.value = '新增角色'
  dialogVisible.value = true
}

function handleEdit(row) {
  Object.assign(form, row)
  isEdit.value = true
  dialogTitle.value = '编辑角色'
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitLoading.value = true
  try {
    if (isEdit.value) {
      await http.put(`/role/${form.id}`, form)
      ElMessage.success('更新成功')
    } else {
      await http.post('/role', form)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchData()
  } catch (e) { /* ignore */ }
  finally { submitLoading.value = false }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定要删除角色「${row.roleName}」吗？`, '警告', { type: 'warning' })
  } catch { return }
  try {
    await http.delete(`/role/${row.id}`)
    ElMessage.success('删除成功')
    fetchData()
  } catch (e) { /* ignore */ }
}

async function handleAssignPerm(row) {
  currentRoleId.value = row.id
  permDialogVisible.value = true
  try {
    const res = await http.get('/menu/tree')
    menuTree.value = res.data || []
    // 回显已选权限
    const permRes = await http.get(`/role/${row.id}/menus`)
    const checkedKeys = permRes.data || []
    nextTick(() => {
      treeRef.value?.setCheckedKeys(checkedKeys)
    })
  } catch (e) { /* ignore */ }
}

async function handleSavePerm() {
  const checkedKeys = treeRef.value?.getCheckedKeys() || []
  const halfCheckedKeys = treeRef.value?.getHalfCheckedKeys() || []
  try {
    await http.put(`/role/${currentRoleId.value}/menus`, { menuIds: [...checkedKeys, ...halfCheckedKeys] })
    ElMessage.success('权限分配成功')
    permDialogVisible.value = false
  } catch (e) { /* ignore */ }
}

onMounted(() => fetchData())
</script>

<template>
  <div class="layout-container">
    <!-- 侧边栏 -->
    <el-aside :width="isCollapse ? '64px' : '220px'" class="layout-aside">
      <div class="logo-box" :class="{ collapsed: isCollapse }">
        <span v-if="!isCollapse" class="logo-text">微服务管理后台</span>
        <span v-else class="logo-text-mini">管理</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        :collapse="isCollapse"
        :collapse-transition="false"
        background-color="#304156"
        text-color="#bfcbd9"
        active-text-color="#409eff"
        router
      >
        <template v-for="item in menuList" :key="item.path">
          <el-menu-item :index="item.path">
            <el-icon><component :is="item.meta.icon" /></el-icon>
            <template #title>{{ item.meta.title }}</template>
          </el-menu-item>
        </template>
      </el-menu>
    </el-aside>

    <!-- 右侧主体 -->
    <div class="layout-main">
      <!-- 顶部栏 -->
      <div class="layout-header">
        <div class="layout-header-left">
          <el-icon class="collapse-btn" @click="isCollapse = !isCollapse">
            <Fold v-if="!isCollapse" /><Expand v-else />
          </el-icon>
        </div>
        <div class="layout-header-right">
          <span style="color: #606266;">欢迎，{{ userStore.userInfo?.username || '管理员' }}</span>
          <el-button type="danger" size="small" plain @click="handleLogout">
            <el-icon><SwitchButton /></el-icon>
            退出
          </el-button>
        </div>
      </div>
      <!-- 内容区 -->
      <router-view />
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessageBox } from 'element-plus'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const isCollapse = ref(false)

const activeMenu = computed(() => route.path)

// 从路由配置中提取菜单，按用户权限过滤
const menuList = computed(() => {
  const homeRoute = router.options.routes.find(r => r.path === '/')
  if (!homeRoute || !homeRoute.children) return []
  const perms = userStore.userInfo?.perms || []
  return homeRoute.children.filter(r => {
    if (!r.meta || !r.meta.title) return false
    // 没有 perm 要求的菜单（如仪表盘）所有人可见
    if (!r.meta.perm) return true
    return perms.includes(r.meta.perm)
  })
})

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      type: 'warning'
    })
  } catch {
    return
  }
  await userStore.logout()
  router.push({ name: 'Login' })
}
</script>

<style scoped>
.logo-box {
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #263445;
  color: #fff;
  font-size: 18px;
  font-weight: bold;
  white-space: nowrap;
}
.logo-box.collapsed {
  font-size: 14px;
}
.collapse-btn {
  font-size: 20px;
  cursor: pointer;
  color: #606266;
}
.collapse-btn:hover {
  color: #409eff;
}
</style>

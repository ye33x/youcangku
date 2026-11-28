<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">个人中心</h2>
        <div class="page-sub">{{ store.state.user?.nickname }} · {{ store.state.user?.phone }}</div>
      </div>
    </div>

    <el-tabs v-model="tab">
      <el-tab-pane label="基本资料" name="info">
        <div class="card form-card">
          <el-form :model="profile" label-width="90px">
            <el-form-item label="昵称"><el-input v-model="profile.nickname" maxlength="20" show-word-limit /></el-form-item>
            <el-form-item label="手机号"><el-input v-model="profile.phone" disabled /></el-form-item>
            <el-form-item label="邮箱"><el-input v-model="profile.email" placeholder="选填" /></el-form-item>
            <el-form-item label="登录密码"><el-button size="small" @click="onChangePwd">修改密码</el-button></el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="onSave">保存修改</el-button>
            </el-form-item>
          </el-form>
        </div>
      </el-tab-pane>

      <el-tab-pane label="收货地址" name="address">
        <div class="addr-grid">
          <div v-for="a in addresses" :key="a.id" class="card addr">
            <div class="addr-head">
              <b>{{ a.receiver }}</b>
              <span class="muted">{{ a.phone }}</span>
              <el-tag v-if="a.isDefault" size="small" type="warning">默认</el-tag>
            </div>
            <div class="addr-text">{{ a.region.join(' ') }} {{ a.detail }}</div>
            <div class="addr-ops">
              <el-button text size="small" @click="openEdit(a)">修改</el-button>
              <el-button v-if="!a.isDefault" text size="small" @click="onSetDefault(a)">设为默认</el-button>
              <el-popconfirm title="确认删除该地址？" @confirm="onRemoveAddress(a)">
                <template #reference><el-button text size="small" type="danger">删除</el-button></template>
              </el-popconfirm>
            </div>
          </div>
          <div class="card addr add" @click="openAdd">
            <el-icon><Plus /></el-icon>新增收货地址
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane :label="`我的收藏（${favProducts.length}）`" name="fav">
        <el-empty v-if="favProducts.length === 0" description="还没有收藏商品">
          <el-button type="primary" @click="$router.push('/user/products')">去逛逛</el-button>
        </el-empty>
        <div v-else class="grid">
          <ProductCard v-for="p in favProducts" :key="p.id" :product="p" @click="$router.push('/user/product/' + p.id)">
            <template #actions>
              <el-button size="small" @click.stop="onUnfav(p)">取消收藏</el-button>
              <el-button size="small" type="primary" @click.stop="onAddCart(p)">加入购物车</el-button>
            </template>
          </ProductCard>
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="addrVisible" :title="editingId ? '修改收货地址' : '新增收货地址'" width="460px">
      <el-form :model="addrForm" label-width="76px">
        <el-form-item label="收货人"><el-input v-model="addrForm.receiver" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="addrForm.phone" /></el-form-item>
        <el-form-item label="所在地区">
          <el-cascader v-model="addrForm.region" :options="regionOptions" style="width: 100%" placeholder="请选择省 / 市 / 区" />
        </el-form-item>
        <el-form-item label="详细地址"><el-input v-model="addrForm.detail" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="设为默认"><el-switch v-model="addrForm.isDefault" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addrVisible = false">取消</el-button>
        <el-button type="primary" @click="onSaveAddress">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import ProductCard from '../../components/ProductCard.vue'
import { fetchAddresses, createAddress, updateAddress, deleteAddress, setDefaultAddress, isReal, fetchProfile, updateProfile } from '../../api'
import { products } from '../../mock/db'
import store from '../../store'

const real = isReal()
const remoteAddresses = ref([])

const tab = ref('info')
const saving = ref(false)
const addrVisible = ref(false)
const editingId = ref(null)

/** 真实模式用后端地址，模拟模式用本地 store */
const addresses = computed(() => (real ? remoteAddresses.value : store.state.addresses))

async function loadAddresses() {
  if (!real) return
  try {
    remoteAddresses.value = await fetchAddresses()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

onMounted(() => {
  loadAddresses()
  loadProfile()
})

/** 真实模式：从后端拉取昵称/邮箱，避免显示本地旧值 */
async function loadProfile() {
  if (!real) return
  try {
    const p = await fetchProfile()
    if (!p) return
    profile.nickname = p.nickname || profile.nickname
    profile.email = p.email || ''
  } catch (e) {
    console.warn('[profile] 加载失败', e.message)
  }
}

const profile = reactive({
  nickname: store.state.user?.nickname || '',
  phone: store.state.user?.phone || '',
  email: 'user01@example.com'
})

const addrForm = reactive({ receiver: '', phone: '', region: ['江苏省', '南京市', '鼓楼区'], detail: '', isDefault: false })

const regionOptions = [
  { value: '江苏省', label: '江苏省', children: [
    { value: '南京市', label: '南京市', children: [{ value: '鼓楼区', label: '鼓楼区' }, { value: '玄武区', label: '玄武区' }] },
    { value: '苏州市', label: '苏州市', children: [{ value: '姑苏区', label: '姑苏区' }] }
  ] },
  { value: '上海市', label: '上海市', children: [
    { value: '上海市', label: '上海市', children: [{ value: '徐汇区', label: '徐汇区' }, { value: '浦东新区', label: '浦东新区' }] }
  ] },
  { value: '广东省', label: '广东省', children: [
    { value: '深圳市', label: '深圳市', children: [{ value: '南山区', label: '南山区' }] }
  ] }
]

const favProducts = computed(() =>
  real ? store.state.favoriteProducts : products.filter((p) => store.state.favorites.includes(p.id))
)

async function onSave() {
  if (!profile.nickname.trim()) {
    ElMessage.warning('昵称不能为空')
    return
  }
  saving.value = true
  try {
    let saved = null
    if (real) {
      saved = await updateProfile({ nickname: profile.nickname, email: profile.email })
    } else {
      await new Promise((r) => setTimeout(r, 600))
    }
    // 同步到本地登录态，顶部导航立即生效
    store.state.user = {
      ...store.state.user,
      nickname: saved?.nickname ?? profile.nickname,
      email: saved?.email ?? profile.email
    }
    sessionStorage.setItem('ygc-user', JSON.stringify(store.state.user))
    ElMessage.success('资料已保存')
  } catch (e) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

function onChangePwd() {
  ElMessage.info('演示环境：修改密码流程省略，真实项目需校验原密码')
}

function resetAddrForm() {
  Object.assign(addrForm, {
    receiver: '',
    phone: '',
    // 真实模式不预填地区，避免用户没选就被存成江苏南京
    region: real ? [] : ['江苏省', '南京市', '鼓楼区'],
    detail: '',
    isDefault: false
  })
}

function openAdd() {
  editingId.value = null
  resetAddrForm()
  addrVisible.value = true
}

function openEdit(a) {
  editingId.value = a.id
  Object.assign(addrForm, {
    receiver: a.receiver,
    phone: a.phone,
    region: [...a.region],
    detail: a.detail,
    isDefault: !!a.isDefault
  })
  addrVisible.value = true
}

async function onSaveAddress() {
  if (!addrForm.receiver || !addrForm.phone || !addrForm.detail || (addrForm.region || []).length < 3) {
    ElMessage.warning('请完整填写收货人、手机号、所在地区与详细地址')
    return
  }
  if (!/^1[3-9]\d{9}$/.test(addrForm.phone)) {
    ElMessage.warning('手机号格式不正确')
    return
  }
  const payload = { ...addrForm, region: [...addrForm.region] }
  try {
    if (real) {
      if (editingId.value) await updateAddress(editingId.value, payload)
      else await createAddress(payload)
      await loadAddresses()
    } else if (editingId.value) {
      store.updateAddress(editingId.value, payload)
    } else {
      store.addAddress(payload)
    }
    ElMessage.success(editingId.value ? '地址已修改' : '地址已添加')
    addrVisible.value = false
    editingId.value = null
    resetAddrForm()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function onRemoveAddress(a) {
  try {
    if (real) {
      await deleteAddress(a.id)
      await loadAddresses()
    } else {
      store.removeAddress(a.id)
    }
    ElMessage.success('地址已删除')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function onSetDefault(a) {
  try {
    if (real) {
      await setDefaultAddress(a.id)
      await loadAddresses()
    } else {
      store.setDefaultAddress(a.id)
    }
    ElMessage.success('已设为默认地址')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function onUnfav(p) {
  store.toggleFavorite(p.id)
  ElMessage.success('已取消收藏')
}

function onAddCart(p) {
  store.addToCart(p.id, 1)
  ElMessage.success('已加入购物车')
}
</script>

<style scoped>
.form-card { max-width: 520px; }
.addr-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; }
.addr-head { display: flex; align-items: center; gap: 8px; }
.addr-text { font-size: 13px; color: var(--ygc-muted); margin: 8px 0; line-height: 1.6; }
.addr-ops { display: flex; gap: 4px; flex-wrap: wrap; align-items: center; }
.addr.add { display: flex; align-items: center; justify-content: center; gap: 6px; color: var(--ygc-muted); border-style: dashed; cursor: pointer; min-height: 120px; }
.grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 14px; }
</style>

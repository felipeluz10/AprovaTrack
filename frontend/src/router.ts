import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from './stores/auth'
import { ApiError } from './api/http'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: () => import('./views/LoginView.vue'), meta: { guest: true } },
    { path: '/forbidden', name: 'forbidden', component: () => import('./views/ForbiddenView.vue') },
    { path: '/', name: 'dashboard', component: () => import('./views/DashboardView.vue'), meta: { requiresAuth: true } },
    { path: '/planning', name: 'planning', component: () => import('./views/PlanningView.vue'), meta: { requiresAuth: true } },
    { path: '/activities', name: 'activities', component: () => import('./views/ActivitiesView.vue'), meta: { requiresAuth: true } },
    { path: '/reviews', name: 'reviews', component: () => import('./views/ReviewsView.vue'), meta: { requiresAuth: true } },
    { path: '/library', name: 'library', component: () => import('./views/LibraryView.vue'), meta: { requiresAuth: true } },
    { path: '/materials', name: 'materials', component: () => import('./views/MaterialsView.vue'), meta: { requiresAuth: true } },
    { path: '/goals', name: 'goals', component: () => import('./views/GoalsView.vue'), meta: { requiresAuth: true } },
    { path: '/contests', name: 'contests', component: () => import('./views/ContestsView.vue'), meta: { requiresAuth: true } },
    { path: '/settings', name: 'settings', component: () => import('./views/SettingsView.vue'), meta: { requiresAuth: true } },
    { path: '/flashcards', name: 'flashcards', component: () => import('./views/FlashcardsView.vue'), meta: { requiresAuth: true } },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  try {
    await auth.restore()
  } catch (error) {
    if (error instanceof ApiError && error.status === 403) return { name: 'forbidden' }
    throw error
  }
  if (to.meta.requiresAuth && !auth.user) return { name: 'login' }
  if (to.meta.guest && auth.user) return { name: 'dashboard' }
})

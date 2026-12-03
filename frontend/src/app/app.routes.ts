import { Routes } from '@angular/router';
import { adminGuard, customerGuard, guestGuard } from './core/guards';

export const routes: Routes = [
  { path: '', title: 'Catálogo', loadComponent: () => import('./features/catalog/catalog-page').then((m) => m.CatalogPage) },
  { path: 'books/:id', title: 'Libro', loadComponent: () => import('./features/catalog/book-detail-page').then((m) => m.BookDetailPage) },
  { path: 'login', title: 'Entrar', canActivate: [guestGuard], loadComponent: () => import('./features/auth/login-page').then((m) => m.LoginPage) },
  { path: 'register', title: 'Registrarse', canActivate: [guestGuard], loadComponent: () => import('./features/auth/register-page').then((m) => m.RegisterPage) },
  { path: 'cart', title: 'Carrito', canActivate: [customerGuard], loadComponent: () => import('./features/cart/cart-page').then((m) => m.CartPage) },
  { path: 'checkout', title: 'Finalizar compra', canActivate: [customerGuard], loadComponent: () => import('./features/checkout/checkout-page').then((m) => m.CheckoutPage) },
  { path: 'orders', title: 'Mis pedidos', canActivate: [customerGuard], loadComponent: () => import('./features/orders/order-list-page').then((m) => m.OrderListPage) },
  { path: 'orders/:id', title: 'Pedido', canActivate: [customerGuard], loadComponent: () => import('./features/orders/order-detail-page').then((m) => m.OrderDetailPage) },
  { path: 'admin/books', title: 'Administrar libros', canActivate: [adminGuard], loadComponent: () => import('./features/admin/admin-book-list-page').then((m) => m.AdminBookListPage) },
  { path: 'admin/books/new', title: 'Nuevo libro', canActivate: [adminGuard], loadComponent: () => import('./features/admin/admin-book-form-page').then((m) => m.AdminBookFormPage) },
  { path: 'admin/books/:id', title: 'Editar libro', canActivate: [adminGuard], loadComponent: () => import('./features/admin/admin-book-form-page').then((m) => m.AdminBookFormPage) },
  { path: 'admin/categories', title: 'Categorías', canActivate: [adminGuard], loadComponent: () => import('./features/admin/admin-categories-page').then((m) => m.AdminCategoriesPage) },
  { path: 'admin/orders', title: 'Administrar pedidos', canActivate: [adminGuard], loadComponent: () => import('./features/admin/admin-order-list-page').then((m) => m.AdminOrderListPage) },
  { path: 'admin/orders/:id', title: 'Pedido', canActivate: [adminGuard], loadComponent: () => import('./features/admin/admin-order-detail-page').then((m) => m.AdminOrderDetailPage) },
  { path: '**', title: 'Página no encontrada', loadComponent: () => import('./features/not-found/not-found-page').then((m) => m.NotFoundPage) },
];

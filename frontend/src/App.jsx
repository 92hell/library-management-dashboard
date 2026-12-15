import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Outlet, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth';
import { Loading } from './components/Feedback';
import Layout from './components/Layout';
import RequireAuth from './components/RequireAuth';
import RequireRole from './components/RequireRole';
import Home from './pages/Home';
import Login from './pages/Login';

/**
 * A page loaded on first use, in its own file, so the first visit downloads only the sign-in page,
 * the home page and the app's frame. While the page's file loads, the page area shows a spinner
 * (the menu stays).
 */
function lazyPage(load) {
  const Page = lazy(load);
  return function LazyPage(props) {
    return (
      <Suspense fallback={<Loading />}>
        <Page {...props} />
      </Suspense>
    );
  };
}

const AuthorEdit = lazyPage(() => import('./pages/AuthorEdit'));
const AuthorList = lazyPage(() => import('./pages/AuthorList'));
const BookDetail = lazyPage(() => import('./pages/BookDetail'));
const BookEdit = lazyPage(() => import('./pages/BookEdit'));
const BookList = lazyPage(() => import('./pages/BookList'));
const BorrowedBookEdit = lazyPage(() => import('./pages/BorrowedBookEdit'));
const BorrowedBookList = lazyPage(() => import('./pages/BorrowedBookList'));
const CardPrintPage = lazyPage(() => import('./pages/CardPrintPage'));
const Catalogue = lazyPage(() => import('./pages/Catalogue'));
const FineList = lazyPage(() => import('./pages/FineList'));
const ForgotPassword = lazyPage(() => import('./pages/ForgotPassword'));
const MemberEdit = lazyPage(() => import('./pages/MemberEdit'));
const MemberList = lazyPage(() => import('./pages/MemberList'));
const MyLoans = lazyPage(() => import('./pages/MyLoans'));
const Notifications = lazyPage(() => import('./pages/Notifications'));
const Profile = lazyPage(() => import('./pages/Profile'));
const ReceiptPage = lazyPage(() => import('./pages/ReceiptPage'));
const Register = lazyPage(() => import('./pages/Register'));
const ReportsPage = lazyPage(() => import('./pages/ReportsPage'));
const ResetPassword = lazyPage(() => import('./pages/ResetPassword'));
const Users = lazyPage(() => import('./pages/Users'));
const VerifyReceipt = lazyPage(() => import('./pages/VerifyReceipt'));

const Librarian = () => (
  <RequireRole role="LIBRARIAN">
    <Outlet />
  </RequireRole>
);
const Customer = () => (
  <RequireRole role="CUSTOMER">
    <Outlet />
  </RequireRole>
);

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route path="/forgot-password" element={<ForgotPassword />} />
      <Route path="/reset-password" element={<ResetPassword />} />
      <Route path="/verify/:number" element={<VerifyReceipt />} />
      <Route
        element={
          <RequireAuth>
            <Layout />
          </RequireAuth>
        }
      >
        <Route index element={<Home />} />
        <Route path="profile" element={<Profile />} />
        <Route path="profile/card" element={<CardPrintPage own />} />
        <Route path="notifications" element={<Notifications />} />
        <Route path="catalogue/:id" element={<BookDetail />} />
        <Route path="receipts/:number" element={<ReceiptPage />} />

        <Route element={<Customer />}>
          <Route path="catalogue" element={<Catalogue />} />
          <Route path="my/loans" element={<MyLoans />} />
        </Route>

        <Route element={<Librarian />}>
          <Route path="borrowed-books" element={<BorrowedBookList />} />
          <Route path="borrowed-books/:id" element={<BorrowedBookEdit />} />
          <Route path="books" element={<BookList />} />
          <Route path="books/:id" element={<BookEdit />} />
          <Route path="authors" element={<AuthorList />} />
          <Route path="authors/:id" element={<AuthorEdit />} />
          <Route path="members" element={<MemberList />} />
          <Route path="members/:id" element={<MemberEdit />} />
          <Route path="members/:id/card" element={<CardPrintPage />} />
          <Route path="fines" element={<FineList />} />
          <Route path="reports" element={<ReportsPage />} />
          <Route path="users" element={<Users />} />
        </Route>
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </AuthProvider>
  );
}

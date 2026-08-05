import { AccountDetailPage } from "./pages/AccountDetailPage";
import { AccountsListPage } from "./pages/AccountsListPage";
import { TransferPage } from "./pages/TransferPage";
import { Link, RouterProvider, useRoute } from "./router";

function Routes() {
  const { segments } = useRoute();

  if (segments[0] === "accounts" && segments[1]) {
    return <AccountDetailPage accountId={segments[1]} />;
  }
  if (segments[0] === "transfer") {
    return <TransferPage />;
  }
  return <AccountsListPage />;
}

export default function App() {
  return (
    <RouterProvider>
      <nav>
        <Link to="/accounts">Accounts</Link>
        <Link to="/transfer">Transfer</Link>
      </nav>
      <Routes />
    </RouterProvider>
  );
}

export function LoadingMessage({ label }: { readonly label: string }) {
  return (
    <p role="status" data-testid="loading-state">
      {label}
    </p>
  );
}

export function ErrorMessage({ message }: { readonly message: string }) {
  return (
    <p role="alert" data-testid="error-state">
      {message}
    </p>
  );
}

export function EmptyMessage({ message }: { readonly message: string }) {
  return <p data-testid="empty-state">{message}</p>;
}

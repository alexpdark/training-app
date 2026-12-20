export function LoadingState({ message }: { message: string }) {
  return <div className="empty-card" role="status">{message}</div>;
}

export function ErrorState({ message, onRetry, onDismiss }: {
  message: string;
  onRetry?: () => void;
  onDismiss?: () => void;
}) {
  return (
    <div className="inline-error" role="alert">
      {message}
      {onRetry && <button onClick={onRetry}>Повторить</button>}
      {onDismiss && <button onClick={onDismiss} aria-label="Закрыть">×</button>}
    </div>
  );
}
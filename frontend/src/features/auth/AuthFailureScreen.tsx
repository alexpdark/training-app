import BrandMark from '../../components/BrandMark';

export default function AuthFailureScreen({ message, canRetry, onRetry }: {
  message: string;
  canRetry: boolean;
  onRetry: () => void;
}) {
  return (
    <main className="auth-screen">
      <BrandMark />
      <p className="eyebrow">ВАША ФОРМА. ВАШ ТЕМП.</p>
      <h1>Тренируйся<br />с умом.</h1>
      <p className="muted" role="alert">{message}</p>
      {canRetry && <button className="primary-button" onClick={onRetry}>Повторить вход</button>}
    </main>
  );
}
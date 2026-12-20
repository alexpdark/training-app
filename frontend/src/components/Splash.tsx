import BrandMark from './BrandMark';

export default function Splash({ message }: { message: string }) {
  return <main className="splash"><BrandMark /><div className="loader" /><p>{message}</p></main>;
}
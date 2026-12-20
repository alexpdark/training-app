export default function PageTitle({ eyebrow, title }: { eyebrow: string; title: string }) {
  return <div className="page-title"><p className="eyebrow">{eyebrow}</p><h1>{title}<span className="accent">.</span></h1></div>;
}
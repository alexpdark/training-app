import { levelLabels } from '../labels';
import type { Program } from '../../api/types';

export default function ProgramCard({ program, onClick }: { program: Program; onClick: () => void }) {
  return (
    <button className="program-card" onClick={onClick}>
      <div className={`program-art art-${program.id % 4}`} aria-hidden="true">
        <span className="art-index">{String(program.id).padStart(2, '0')}</span>
        <span className="art-lines" />
        <span className="art-label">TRAIN<br />SMART</span>
      </div>
      <div className="program-info">
        <div className="program-meta"><span>{program.accessType === 'FREE' ? 'БЕСПЛАТНО' : 'ПЛАН ПРО'}</span><span>{levelLabels[program.difficulty]}</span></div>
        <h3>{program.title}</h3>
        <p className="program-description">{program.description}</p>
        <div className="program-footer">
          <span>{program.durationWeeks} нед. <i /> {program.workoutCount} тренировок</span>
          <span className="program-price">{program.accessType === 'FREE' ? '0 ₽' : `${program.priceStars} ⭐`}</span>
        </div>
      </div>
    </button>
  );
}
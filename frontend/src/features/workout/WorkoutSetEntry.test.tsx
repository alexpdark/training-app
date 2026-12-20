import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import WorkoutSetEntry from './WorkoutSetEntry';

describe('WorkoutSetEntry', () => {
  it('notifies when the user records a set', () => {
    const onToggle = vi.fn();
    render(<WorkoutSetEntry
      set={{ id: 8, setNo: 1, actualWeightKg: null, actualReps: null, completed: false }}
      prescribedReps="8-12"
      weight={null}
      reps={null}
      saving={false}
      onWeightChange={vi.fn()}
      onRepsChange={vi.fn()}
      onToggle={onToggle}
    />);

    fireEvent.click(screen.getByRole('button', { name: 'Отметить подход' }));

    expect(onToggle).toHaveBeenCalledOnce();
  });
});
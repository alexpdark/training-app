import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import ProfilePage from './ProfilePage';

describe('ProfilePage', () => {
  it('submits the profile form values', () => {
    const onSave = vi.fn().mockResolvedValue(undefined);
    render(<ProfilePage profile={null} isSaving={false} onSave={onSave} />);

    fireEvent.submit(screen.getByRole('button', { name: /сохранить профиль/i }).closest('form')!);

    expect(onSave).toHaveBeenCalledOnce();
    expect(onSave.mock.calls[0][1]).toMatchObject({
      name: '', age: 25, heightCm: 170, trainingGoal: 'GENERAL_FITNESS',
    });
  });
});
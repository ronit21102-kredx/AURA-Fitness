export type Row = Record<string, unknown>;
export type Goal = { id: string; type: string; target_value: number; unit: string; status: string; starts_on: string; target_on?: string | null };
export type Measurement = { id: string; measured_on: string; type: string; measured_value: number; unit: string };
export type WorkoutAssignment = { id: string; scheduled_on: string; status: string; workout_day_id: string; revision?: WorkoutRevision };
export type WorkoutRevision = { id: string; days: WorkoutDay[] };
export type WorkoutDay = { id: string; name?: string; title?: string; exercises: WorkoutExercise[] };
export type WorkoutExercise = { exerciseId: string; name?: string; sets: WorkoutSet[] };
export type WorkoutSet = { id: string; reps?: number; durationSeconds?: number; distanceM?: number; weightKg?: number };
export type WorkoutLog = { id: string; assignment_id: string; status: string; performed_on: string; client_feedback?: string; created_at: string; client_account_id?: string };
export type MealLog = { id: string; eaten_at: string; meal_type: string; note?: string; items?: { name: string; quantity?: number; kcal?: number }[] };
export type WaterIntake = { id: string; volume_ml: number; consumed_at: string };
export type NutritionAssignment = { id: string; revision?: { content?: { dailyKcal?: number; proteinG?: number; carbsG?: number; fatG?: number; waterMl?: number } } };
export type Relationship = { id: string; client_account_id: string; trainer_account_id: string; client_name?: string; trainer_name?: string; client_email?: string; trainer_email?: string; status: string; grant_scopes: string; invited_at: string };
export type TrainerProfile = { account_id: string; capacity: number; bio?: string; certification?: string };
export type TrainerDashboard = { activeClients: number; scheduledWorkouts: number; completedWorkouts: number; pendingReviews: number };

export function localDate(offsetDays = 0) {
  const date = new Date();
  date.setDate(date.getDate() + offsetDays);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
}

export function timeZone() {
  try { return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'; }
  catch { return 'UTC'; }
}

export function numberOrNull(value: string) {
  const parsed = Number(value);
  return value.trim() && Number.isFinite(parsed) && parsed >= 0 ? parsed : null;
}

export function scopes(relationship: Relationship) {
  return relationship.grant_scopes.split(',').map(scope => scope.trim());
}

const scopeLabels: Record<string, string> = {
  'profile:read': 'profile', 'goals:read': 'goals',
  'workouts:read': 'workouts', 'workouts:write': 'training plans',
  'nutrition:read': 'nutrition', 'nutrition:write': 'nutrition plans',
  'progress:read': 'progress', 'photos:read': 'photos',
  'feedback:write': 'feedback',
};

export function readableScopes(values: string[]) {
  return [...new Set(values.filter(value => value !== 'history:read').map(value => scopeLabels[value] || value))].join(', ');
}

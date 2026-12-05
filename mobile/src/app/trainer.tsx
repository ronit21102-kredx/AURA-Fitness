import { useState } from 'react';
import { router } from 'expo-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pressable, View } from 'react-native';
import { Image } from 'expo-image';
import { Action, Field, Notice, palette, Screen } from '../components/aura';
import { InfoCard, LoadState, PageTitle, SectionTitle } from '../components/feature';
import { Text } from '../components/ui/text';
import { ApiError, apiUrl } from '../lib/api';
import { localDate, numberOrNull, readableScopes, scopes, timeZone, type Goal, type MealLog, type Measurement, type Relationship, type TrainerDashboard, type TrainerProfile, type WorkoutLog } from '../lib/fitness';
import { useSession } from '../lib/session';

type Exercise = { id: string; name: string };
type PublishedPlan = { id: string; revisionId: string; dayId: string };
const defaultScopes = ['profile:read', 'goals:read', 'workouts:read', 'workouts:write', 'nutrition:read', 'nutrition:write', 'progress:read', 'photos:read', 'feedback:write'];

export default function Trainer() {
  const { account, request, token } = useSession();
  const queryClient = useQueryClient();
  const [bio, setBio] = useState('');
  const [capacity, setCapacity] = useState('10');
  const [clientEmail, setClientEmail] = useState('');
  const [selected, setSelected] = useState<Relationship | null>(null);
  const [feedback, setFeedback] = useState('');
  const [exerciseName, setExerciseName] = useState('');
  const [planName, setPlanName] = useState('Strength session');
  const [reps, setReps] = useState('10');
  const [exerciseId, setExerciseId] = useState('');
  const [published, setPublished] = useState<PublishedPlan | null>(null);
  const [kcal, setKcal] = useState('');
  const [nutritionPlan, setNutritionPlan] = useState<{ id: string; revisionId: string } | null>(null);
  const today = localDate();
  const profile = useQuery({ queryKey: ['trainer-profile', account?.id], queryFn: () => request<TrainerProfile>('/me/trainer-profile'), retry: false });
  const isTrainer = !!profile.data;
  const dashboard = useQuery({ queryKey: ['trainer-dashboard', account?.id, today], queryFn: () => request<TrainerDashboard>(`/trainers/me/dashboard?from=${today}&to=${today}`), enabled: isTrainer });
  const relationships = useQuery({ queryKey: ['relationships', account?.id], queryFn: () => request<Relationship[]>('/me/coaching-relationships'), enabled: isTrainer });
  const reviews = useQuery({ queryKey: ['reviews', account?.id], queryFn: () => request<WorkoutLog[]>('/trainers/me/pending-reviews'), enabled: isTrainer });
  const exercises = useQuery({ queryKey: ['exercises', account?.id], queryFn: () => request<Exercise[]>('/exercises'), enabled: isTrainer });
  const activeClients = relationships.data?.filter(item => item.trainer_account_id === account?.id && item.status === 'ACTIVE') ?? [];
  const selectedScopes = selected ? scopes(selected) : [];
  const clientId = selected?.client_account_id;
  const clientGoals = useQuery({ queryKey: ['trainer-client', clientId, 'goals'], queryFn: () => request<Goal[]>(`/clients/${clientId}/goals`), enabled: !!clientId && selectedScopes.includes('goals:read') });
  const clientLogs = useQuery({ queryKey: ['trainer-client', clientId, 'logs'], queryFn: () => request<WorkoutLog[]>(`/clients/${clientId}/workout-logs?limit=20`), enabled: !!clientId && selectedScopes.includes('workouts:read') });
  const clientMeals = useQuery({ queryKey: ['trainer-client', clientId, 'meals'], queryFn: () => request<MealLog[]>(`/clients/${clientId}/meal-logs?limit=20`), enabled: !!clientId && selectedScopes.includes('nutrition:read') });
  const clientMeasurements = useQuery({ queryKey: ['trainer-client', clientId, 'measurements'], queryFn: () => request<Measurement[]>(`/clients/${clientId}/measurements?limit=20`), enabled: !!clientId && selectedScopes.includes('progress:read') });
  const clientPhotos = useQuery({ queryKey: ['trainer-client', clientId, 'photos'], queryFn: () => request<{ id: string; taken_on: string }[]>(`/clients/${clientId}/progress-photos`), enabled: !!clientId && selectedScopes.includes('photos:read') });
  const clientProfile = useQuery({ queryKey: ['trainer-client', clientId, 'profile'], queryFn: () => request<{ height_cm?: number; fitness_level?: string }>(`/clients/${clientId}/fitness-profile`), enabled: !!clientId && selectedScopes.includes('profile:read') });

  const createProfile = useMutation({ mutationFn: () => request('/me/trainer-profile', { method: 'POST', body: JSON.stringify({ bio: bio.trim(), capacity: Number(capacity) }) }), onSuccess: async () => { await queryClient.invalidateQueries({ queryKey: ['trainer-profile'] }); } });
  const invite = useMutation({ mutationFn: () => request('/me/coaching-invitations', { method: 'POST', body: JSON.stringify({ clientEmail: clientEmail.trim(), scopes: defaultScopes }) }), onSuccess: async () => { setClientEmail(''); await queryClient.invalidateQueries({ queryKey: ['relationships'] }); } });
  const createExercise = useMutation({ mutationFn: () => request<Exercise>('/me/exercises', { method: 'POST', body: JSON.stringify({ name: exerciseName.trim(), movementType: 'STRENGTH' }) }), onSuccess: async exercise => { setExerciseName(''); setExerciseId(exercise.id); await queryClient.invalidateQueries({ queryKey: ['exercises'] }); } });
  const createWorkoutPlan = useMutation({
    mutationFn: async () => {
      const plan = await request<{ id: string; current_revision_id: string }>(`/clients/${clientId}/workout-plans`, { method: 'POST', body: JSON.stringify({ relationshipId: selected?.id, name: planName.trim(), days: [{ name: planName.trim(), exercises: [{ exerciseId, name: exercises.data?.find(item => item.id === exerciseId)?.name || 'Exercise', sets: [{ reps: Number(reps) }] }] }] }) });
      const revisions = await request<{ content_json: string }[]>(`/workout-plans/${plan.id}/revisions`);
      const days = JSON.parse(revisions[0].content_json) as { id: string }[];
      return { id: plan.id, revisionId: plan.current_revision_id, dayId: days[0]?.id };
    },
    onSuccess: result => setPublished(result),
  });
  const assignWorkout = useMutation({ mutationFn: () => request(`/workout-plans/${published?.id}/assignments`, { method: 'POST', body: JSON.stringify({ revisionId: published?.revisionId, workoutDayId: published?.dayId, scheduledOn: localDate(1), timezoneId: timeZone() }) }), onSuccess: async () => { setPublished(null); await queryClient.invalidateQueries({ queryKey: ['trainer-dashboard'] }); } });
  const createNutritionPlan = useMutation({ mutationFn: () => request<{ id: string; current_revision_id: string }>(`/clients/${clientId}/nutrition-plans`, { method: 'POST', body: JSON.stringify({ relationshipId: selected?.id, name: 'Daily nutrition', dailyKcal: Number(kcal) }) }), onSuccess: result => setNutritionPlan({ id: result.id, revisionId: result.current_revision_id }) });
  const assignNutrition = useMutation({ mutationFn: () => request(`/nutrition-plans/${nutritionPlan?.id}/assignments`, { method: 'POST', body: JSON.stringify({ revisionId: nutritionPlan?.revisionId, startsOn: localDate() }) }), onSuccess: () => { setNutritionPlan(null); setKcal(''); } });
  const review = useMutation({
    mutationFn: async (id: string) => {
      if (feedback.trim()) await request(`/workout-logs/${id}/feedback`, { method: 'POST', body: JSON.stringify({ text: feedback.trim() }) });
      return request(`/workout-logs/${id}/review`, { method: 'POST', body: '{}' });
    },
    onSuccess: async () => { setFeedback(''); await queryClient.invalidateQueries({ queryKey: ['reviews'] }); },
  });

  return <Screen>
    <View style={{ marginBottom: 20 }}><Action title="Back to app" variant="outline" onPress={() => router.replace('/coach')} /></View>
    <PageTitle eyebrow="Trainer workspace" title="Coaching" subtitle="Plan, support, and review your clients." />
    {profile.isPending ? <LoadState loading /> : profile.error && !(profile.error instanceof ApiError && profile.error.status === 404) ? <LoadState error={profile.error} retry={() => void profile.refetch()} /> : null}
    {!isTrainer && !profile.isPending ? <View style={{ gap: 14 }}>
      <InfoCard title="Set up your trainer profile" detail="You can invite clients after creating a profile." />
      <Field label="Bio (optional)" placeholder="Your coaching approach" value={bio} onChangeText={setBio} />
      <Field label="Client capacity" placeholder="10" keyboardType="numeric" value={capacity} onChangeText={setCapacity} />
      {createProfile.error ? <Notice danger>{createProfile.error.message}</Notice> : null}
      <Action title="Start coaching" disabled={createProfile.isPending || numberOrNull(capacity) === null || Number(capacity) < 1} onPress={() => createProfile.mutate()} />
    </View> : null}
    {isTrainer ? <>
      <InfoCard title={`${dashboard.data?.activeClients ?? 0} active clients`} detail={`${dashboard.data?.pendingReviews ?? 0} reviews waiting · ${dashboard.data?.completedWorkouts ?? 0} workouts completed today`} />
      <LoadState loading={dashboard.isPending} error={dashboard.error} retry={() => void dashboard.refetch()} />
      <SectionTitle>Invite a client</SectionTitle>
      <View style={{ gap: 12 }}>
        <Field label="Client email" placeholder="client@example.com" keyboardType="email-address" autoCapitalize="none" value={clientEmail} onChangeText={setClientEmail} />
        <Text style={{ color: palette.muted, fontSize: 12 }}>Your client chooses whether to accept access to their profile, goals, workouts, nutrition, progress, and photos.</Text>
        {invite.error ? <Notice danger>{invite.error.message}</Notice> : null}
        <Action title={invite.isPending ? 'Sending…' : 'Send invitation'} disabled={invite.isPending || !clientEmail.includes('@')} onPress={() => invite.mutate()} />
      </View>
      <SectionTitle>Clients</SectionTitle>
      <LoadState loading={relationships.isPending} error={relationships.error} empty={!relationships.isPending && activeClients.length === 0} retry={() => void relationships.refetch()} />
      {activeClients.map(item => <InfoCard key={item.id} title={item.client_name || item.client_email || 'Client'} detail={item.client_email || 'Active'} onPress={() => { setSelected(item); setPublished(null); setNutritionPlan(null); }} accent={selected?.id === item.id ? palette.accent : undefined} />)}
      {relationships.data?.filter(item => item.trainer_account_id === account?.id && item.status === 'INVITED').map(item => <InfoCard key={item.id} title={item.client_name || item.client_email || 'Invited client'} detail="Invitation pending" />)}
      {selected ? <>
        <SectionTitle>{selected.client_name || 'Client'} overview</SectionTitle>
        <Text style={{ color: palette.muted, marginBottom: 12 }}>Access: {readableScopes(selectedScopes)}</Text>
        {clientProfile.data ? <InfoCard title="Fitness profile" detail={`${clientProfile.data.height_cm || '—'} cm · ${clientProfile.data.fitness_level || 'Level not set'}`} /> : null}
        <LoadState loading={clientGoals.isPending && clientGoals.fetchStatus === 'fetching'} error={clientGoals.error} />
        {clientGoals.data?.slice(0, 3).map(goal => <InfoCard key={goal.id} title={`${goal.type}: ${goal.target_value} ${goal.unit}`} detail={`Goal · ${goal.status}`} />)}
        {clientLogs.data?.slice(0, 3).map(log => <InfoCard key={log.id} title={`${log.status} workout`} detail={log.performed_on} />)}
        {clientMeals.data?.slice(0, 3).map(meal => <InfoCard key={meal.id} title={meal.items?.map(item => item.name).join(', ') || meal.meal_type} detail="Recent meal" />)}
        {clientMeasurements.data?.slice(0, 3).map(item => <InfoCard key={item.id} title={`${item.measured_value} ${item.unit}`} detail={`${item.type} · ${item.measured_on}`} />)}
        {clientPhotos.data?.slice(0, 3).map(photo => <View key={photo.id} style={{ marginBottom: 12 }}>
          {token ? <Image source={{ uri: apiUrl(`/clients/${clientId}/progress-photos/${photo.id}/download`), headers: { Authorization: `Bearer ${token}` } }} cachePolicy="none" contentFit="cover" style={{ width: '100%', height: 200 }} /> : null}
          <Text style={{ color: palette.muted, marginTop: 6 }}>{photo.taken_on}</Text>
        </View>)}
        {selectedScopes.includes('workouts:write') ? <>
          <SectionTitle>Assign a workout</SectionTitle>
          <View style={{ gap: 12 }}>
            {exercises.data?.length === 0 ? <InfoCard title="Create an exercise first" /> : null}
            <Field label="New exercise (optional)" placeholder="e.g. Goblet squat" value={exerciseName} onChangeText={setExerciseName} />
            {createExercise.error ? <Notice danger>{createExercise.error.message}</Notice> : null}
            <Action title="Add exercise" variant="outline" disabled={createExercise.isPending || !exerciseName.trim()} onPress={() => createExercise.mutate()} />
            {exercises.data?.map(item => <Pressable key={item.id} onPress={() => setExerciseId(item.id)} accessibilityRole="button" accessibilityState={{ selected: item.id === exerciseId }} style={{ padding: 13, borderWidth: 1, borderColor: item.id === exerciseId ? palette.text : palette.border }}><Text style={{ color: palette.text }}>{item.name}</Text></Pressable>)}
            <Field label="Session name" placeholder="Strength session" value={planName} onChangeText={setPlanName} />
            <Field label="Target reps" placeholder="10" keyboardType="numeric" value={reps} onChangeText={setReps} />
            {createWorkoutPlan.error ? <Notice danger>{createWorkoutPlan.error.message}</Notice> : null}
            <Action title={createWorkoutPlan.isPending ? 'Publishing…' : 'Publish workout plan'} disabled={createWorkoutPlan.isPending || !exerciseId || !planName.trim() || numberOrNull(reps) === null || Number(reps) <= 0} onPress={() => createWorkoutPlan.mutate()} />
            {published ? <Action title={assignWorkout.isPending ? 'Scheduling…' : 'Schedule for tomorrow'} disabled={assignWorkout.isPending || !published.dayId} onPress={() => assignWorkout.mutate()} /> : null}
            {assignWorkout.error ? <Notice danger>{assignWorkout.error.message}</Notice> : null}
          </View>
        </> : null}
        {selectedScopes.includes('nutrition:write') ? <>
          <SectionTitle>Assign nutrition</SectionTitle>
          <View style={{ gap: 12 }}>
            <Field label="Daily calories" placeholder="e.g. 2200" keyboardType="numeric" value={kcal} onChangeText={setKcal} />
            {createNutritionPlan.error ? <Notice danger>{createNutritionPlan.error.message}</Notice> : null}
            <Action title="Publish nutrition plan" disabled={createNutritionPlan.isPending || numberOrNull(kcal) === null || Number(kcal) <= 0} onPress={() => createNutritionPlan.mutate()} />
            {nutritionPlan ? <Action title="Start plan today" disabled={assignNutrition.isPending} onPress={() => assignNutrition.mutate()} /> : null}
            {assignNutrition.error ? <Notice danger>{assignNutrition.error.message}</Notice> : null}
          </View>
        </> : null}
      </> : null}
      <SectionTitle>Pending reviews</SectionTitle>
      <LoadState loading={reviews.isPending} error={reviews.error} empty={!reviews.isPending && reviews.data?.length === 0} retry={() => void reviews.refetch()} />
      {reviews.data?.map(log => <View key={log.id} style={{ gap: 10, marginBottom: 18 }}>
        <InfoCard title={`${activeClients.find(item => item.client_account_id === log.client_account_id)?.client_name || 'Client'} · ${log.status}`} detail={`Performed ${log.performed_on}`} />
        <Field label="Feedback (optional)" placeholder="A note for your client" value={feedback} onChangeText={setFeedback} />
        <Action title="Mark reviewed" disabled={review.isPending} onPress={() => review.mutate(log.id)} />
      </View>)}
      {review.error ? <Notice danger>{review.error.message}</Notice> : null}
    </> : null}
  </Screen>;
}

import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pressable, View } from 'react-native';
import { Action, Field, Notice, palette, Screen } from '../../components/aura';
import { InfoCard, LoadState, PageTitle, SectionTitle } from '../../components/feature';
import { Text } from '../../components/ui/text';
import { localDate, type WorkoutAssignment, type WorkoutDay } from '../../lib/fitness';
import { useSession } from '../../lib/session';

export default function Workouts() {
  const { account, request } = useSession();
  const queryClient = useQueryClient();
  const [selected, setSelected] = useState<string | null>(null);
  const [actual, setActual] = useState<Record<string, string>>({});
  const [weights, setWeights] = useState<Record<string, string>>({});
  const [feedback, setFeedback] = useState('');
  const from = localDate();
  const to = localDate(14);
  const list = useQuery({ queryKey: ['workouts', account?.id, from], queryFn: () => request<WorkoutAssignment[]>(`/me/workout-assignments?from=${from}&to=${to}`) });
  const detail = useQuery({ queryKey: ['workout', account?.id, selected], queryFn: () => request<WorkoutAssignment>(`/me/workout-assignments/${selected}`), enabled: !!selected });
  const day: WorkoutDay | undefined = useMemo(() => detail.data?.revision?.days?.find(item => item.id === detail.data?.workout_day_id), [detail.data]);
  const prescribed = day?.exercises.flatMap((exercise, exerciseIndex) => exercise.sets.map((set, setIndex) => ({ exercise, exerciseIndex, set, setIndex }))) ?? [];
  const performedSets = prescribed.filter(({ set }) => actual[set.id]?.trim()).map(({ set }) => {
    const metric = set.reps != null ? 'reps' : set.durationSeconds != null ? 'durationSeconds' : 'distanceM';
    return { prescribedSetId: set.id, [metric]: Number(actual[set.id]), ...(weights[set.id]?.trim() ? { weightKg: Number(weights[set.id]) } : {}) };
  });
  const valuesValid = prescribed.every(({ set }) => actual[set.id]?.trim() && numberIsValid(actual[set.id]) && (!weights[set.id]?.trim() || numberIsValid(weights[set.id])));
  const log = useMutation({
    mutationFn: (status: 'COMPLETED' | 'PARTIAL' | 'SKIPPED') => request(`/me/workout-assignments/${selected}/logs`, {
      method: 'POST',
      headers: { 'Idempotency-Key': selected || '' },
      body: JSON.stringify({ status, performedOn: localDate(), clientFeedback: feedback.trim() || null,
        sets: status === 'SKIPPED' ? [] : performedSets }),
    }),
    onSuccess: async () => { setSelected(null); setActual({}); setWeights({}); setFeedback(''); await queryClient.invalidateQueries({ queryKey: ['workouts'] }); await queryClient.invalidateQueries({ queryKey: ['dashboard'] }); await queryClient.invalidateQueries({ queryKey: ['workout-logs'] }); },
  });

  return <Screen>
    <PageTitle eyebrow="The training plan" title="Workouts" subtitle="Your upcoming sessions and completed effort." />
    {selected ? <>
      <Pressable accessibilityRole="button" onPress={() => setSelected(null)} style={{ minHeight: 44 }}><Text style={{ color: palette.text, fontSize: 12, fontWeight: '600', letterSpacing: 1, marginBottom: 20 }}>← ALL WORKOUTS</Text></Pressable>
      <LoadState loading={detail.isPending} error={detail.error} retry={() => void detail.refetch()} />
      {detail.data ? <>
        <InfoCard title={day?.name || day?.title || 'Workout session'} detail={`${detail.data.scheduled_on} · ${detail.data.status}`} />
        <SectionTitle>Prescribed sets</SectionTitle>
        {prescribed.map(({ exercise, exerciseIndex, set, setIndex }) => <View key={set.id} style={{ paddingVertical: 20, borderTopWidth: 1, borderColor: palette.border }}>
          <Text style={{ color: palette.text, marginBottom: 5, fontWeight: '700' }}>{exercise.name || `Exercise ${exerciseIndex + 1}`} · Set {setIndex + 1}</Text>
          <Text style={{ color: palette.muted, marginBottom: 8 }}>{set.reps ? `${set.reps} target reps` : set.durationSeconds ? `${set.durationSeconds} seconds` : `${set.distanceM ?? 0} m`}</Text>
          <Field label={set.reps != null ? 'Actual reps' : set.durationSeconds != null ? 'Actual seconds' : 'Actual metres'} placeholder="Enter completed amount" keyboardType="decimal-pad" value={actual[set.id] || ''} onChangeText={value => setActual(previous => ({ ...previous, [set.id]: value }))} />
          <View style={{ marginTop: 8 }}><Field label="Weight in kg (optional)" placeholder="e.g. 20" keyboardType="decimal-pad" value={weights[set.id] || ''} onChangeText={value => setWeights(previous => ({ ...previous, [set.id]: value }))} /></View>
        </View>)}
        {detail.data.status === 'SCHEDULED' ? <View style={{ gap: 12, marginTop: 14 }}>
          <Field label="How did it feel? (optional)" placeholder="A quick note for your coach" value={feedback} onChangeText={setFeedback} />
          {log.error ? <Notice danger>{log.error.message}</Notice> : null}
          <Action title={log.isPending ? 'Saving…' : 'Complete workout'} disabled={log.isPending || prescribed.length === 0 || !valuesValid} onPress={() => log.mutate('COMPLETED')} />
          <Action title="Log partial workout" variant="outline" disabled={log.isPending || performedSets.length === 0 || performedSets.some(set => !Object.values(set).every(value => typeof value === 'string' || Number.isFinite(value)))} onPress={() => log.mutate('PARTIAL')} />
          <Action title="Mark as skipped" variant="outline" disabled={log.isPending} onPress={() => log.mutate('SKIPPED')} />
        </View> : <InfoCard title="Workout logged" detail="Your coach can review this session." />}
      </> : null}
    </> : <>
      <LoadState loading={list.isPending} error={list.error} empty={list.data?.length === 0} retry={() => void list.refetch()} />
      {list.data?.map((item, index) => <InfoCard key={item.id} title={`Session ${String(index + 1).padStart(2, '0')} · ${item.scheduled_on}`} detail={item.status === 'LOGGED' ? 'Completed' : 'Open session and log your training'} onPress={() => { setSelected(item.id); setActual({}); setWeights({}); }} />)}
    </>}
  </Screen>;
}

function numberIsValid(value: string) { return value.trim().length > 0 && Number.isFinite(Number(value)) && Number(value) >= 0; }

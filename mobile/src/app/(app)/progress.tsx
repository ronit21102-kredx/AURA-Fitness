import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Alert, Platform, Pressable, View } from 'react-native';
import { Image } from 'expo-image';
import * as ImagePicker from 'expo-image-picker';
import { Action, Field, Notice, palette, Screen } from '../../components/aura';
import { InfoCard, LoadState, PageTitle, SectionTitle } from '../../components/feature';
import { Text } from '../../components/ui/text';
import { localDate, numberOrNull, type Goal, type Measurement } from '../../lib/fitness';
import { useSession } from '../../lib/session';
import { apiUrl, ApiError } from '../../lib/api';

const goalTypes = { WEIGHT: 'kg', BODY_FAT: 'percent', STEPS: 'count', DISTANCE: 'km', WORKOUTS: 'count' } as const;
type GoalType = keyof typeof goalTypes;

export default function Progress() {
  const { account, request, token } = useSession();
  const queryClient = useQueryClient();
  const [goalType, setGoalType] = useState<GoalType>('WEIGHT');
  const [target, setTarget] = useState('');
  const [measurement, setMeasurement] = useState('');
  const [selectedGoal, setSelectedGoal] = useState<string | null>(null);
  const [progressValue, setProgressValue] = useState('');
  const goals = useQuery({ queryKey: ['goals', account?.id], queryFn: () => request<Goal[]>('/me/goals') });
  const measurements = useQuery({ queryKey: ['measurements', account?.id], queryFn: () => request<Measurement[]>('/me/measurements?limit=30') });
  const photos = useQuery({ queryKey: ['photos', account?.id], queryFn: () => request<{ id: string; taken_on: string; note?: string }[]>('/me/progress-photos') });
  const progress = useQuery({ queryKey: ['goal-progress', selectedGoal], queryFn: () => request<{ id: string; progress_value: number; recorded_on: string }[]>(`/me/goals/${selectedGoal}/progress`), enabled: !!selectedGoal });
  const addGoal = useMutation({
    mutationFn: () => request('/me/goals', { method: 'POST', body: JSON.stringify({ type: goalType, unit: goalTypes[goalType], targetValue: Number(target), startsOn: localDate() }) }),
    onSuccess: async () => { setTarget(''); await queryClient.invalidateQueries({ queryKey: ['goals'] }); },
  });
  const addMeasurement = useMutation({
    mutationFn: () => request('/me/measurements', { method: 'POST', body: JSON.stringify({ type: 'WEIGHT', unit: 'kg', value: Number(measurement), measuredOn: localDate() }) }),
    onSuccess: async () => { setMeasurement(''); await queryClient.invalidateQueries({ queryKey: ['measurements'] }); await queryClient.invalidateQueries({ queryKey: ['dashboard'] }); },
  });
  const addProgress = useMutation({
    mutationFn: () => request(`/me/goals/${selectedGoal}/progress`, { method: 'POST', body: JSON.stringify({ value: Number(progressValue), recordedOn: localDate() }) }),
    onSuccess: async () => { setProgressValue(''); await queryClient.invalidateQueries({ queryKey: ['goal-progress', selectedGoal] }); },
  });
  const addPhoto = useMutation({
    mutationFn: async () => {
      if (Platform.OS === 'web') throw new Error('Add progress photos in Expo Go on your phone.');
      const picked = await ImagePicker.launchImageLibraryAsync({ mediaTypes: ['images'], allowsEditing: true, quality: 0.8 });
      if (picked.canceled) return;
      const asset = picked.assets[0];
      const { File } = await import('expo-file-system');
      const { fetch: expoFetch } = await import('expo/fetch');
      const file = new File(asset.uri);
      const mediaType = asset.mimeType || file.type;
      if (!['image/jpeg', 'image/png', 'image/webp'].includes(mediaType)) throw new Error('Choose a JPEG, PNG, or WebP image.');
      if (!file.size || file.size > 10_000_000) throw new Error('Choose an image smaller than 10 MB.');
      const intent = await request<{ id: string }>('/me/media/upload-intents', { method: 'POST', body: JSON.stringify({ mediaType, sizeBytes: file.size }) });
      const response = await expoFetch(apiUrl(`/me/media/${intent.id}/content`), { method: 'PUT', headers: { Authorization: `Bearer ${token}`, 'Content-Type': mediaType }, body: file });
      if (!response.ok) throw new ApiError(response.status, `Photo upload failed (${response.status})`);
      return request(`/me/media/${intent.id}/finalize`, { method: 'POST', body: JSON.stringify({ takenOn: localDate() }) });
    },
    onSuccess: async () => { await queryClient.invalidateQueries({ queryKey: ['photos'] }); },
  });
  const deletePhoto = useMutation({ mutationFn: (id: string) => request(`/me/progress-photos/${id}`, { method: 'DELETE' }), onSuccess: async () => { await queryClient.invalidateQueries({ queryKey: ['photos'] }); } });

  return <Screen>
    <PageTitle eyebrow="Your journey" title="Progress" subtitle="A record of every step forward." />
    {measurements.data?.length ? <View style={{ borderTopWidth: 1, borderBottomWidth: 1, borderColor: palette.border, paddingVertical: 21, marginBottom: 16 }}>
      <Text style={{ color: palette.muted, fontSize: 11, letterSpacing: 1.5 }}>LATEST WEIGHT CHECK-IN</Text>
      <Text style={{ color: palette.text, fontSize: 48, fontWeight: '300', marginTop: 5 }}>{measurements.data.find(item => item.type === 'WEIGHT')?.measured_value ?? '—'}<Text style={{ fontSize: 18 }}> kg</Text></Text>
      <Text style={{ color: palette.muted, fontSize: 13 }}>A moment in your journey, not the whole story.</Text>
    </View> : null}
    <SectionTitle>Goals</SectionTitle>
    <LoadState loading={goals.isPending} error={goals.error} empty={!goals.isPending && goals.data?.length === 0} retry={() => void goals.refetch()} />
    {goals.data?.map(goal => <InfoCard key={goal.id} title={`${goal.target_value} ${goal.type === 'WORKOUTS' ? 'workouts' : goal.type === 'STEPS' ? 'steps' : goal.unit + ' ' + goal.type.toLowerCase().replace('_', ' ')}`} detail={`${goal.status} · Started ${goal.starts_on}`} onPress={() => setSelectedGoal(goal.id === selectedGoal ? null : goal.id)} />)}
    {selectedGoal ? <View style={{ gap: 12, marginBottom: 22 }}>
      <LoadState loading={progress.isPending} error={progress.error} retry={() => void progress.refetch()} />
      {progress.data?.slice(0, 3).map(item => <Text key={item.id} style={{ color: palette.muted }}>{item.recorded_on}: {item.progress_value}</Text>)}
      <Field label="New progress value" placeholder="Enter current value" keyboardType="decimal-pad" value={progressValue} onChangeText={setProgressValue} />
      {addProgress.error ? <Notice danger>{addProgress.error.message}</Notice> : null}
      <Action title={addProgress.isPending ? 'Saving…' : 'Record progress'} disabled={addProgress.isPending || numberOrNull(progressValue) === null || Number(progressValue) <= 0} onPress={() => addProgress.mutate()} />
    </View> : null}
    <SectionTitle>Set a new goal</SectionTitle>
    <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginBottom: 14 }}>
      {(Object.keys(goalTypes) as GoalType[]).map(type => <Pressable key={type} onPress={() => setGoalType(type)} accessibilityRole="button" accessibilityState={{ selected: type === goalType }} style={{ paddingHorizontal: 13, paddingVertical: 11, borderWidth: 1, borderColor: type === goalType ? palette.text : palette.border, backgroundColor: type === goalType ? palette.text : palette.background }}>
        <Text style={{ color: type === goalType ? palette.white : palette.text, fontWeight: '600', fontSize: 11, letterSpacing: 0.7 }}>{type.replace('_', ' ')}</Text>
      </Pressable>)}
    </View>
    <View style={{ gap: 12 }}>
      <Field label={`Target (${goalTypes[goalType]})`} placeholder="Enter a target" keyboardType="decimal-pad" value={target} onChangeText={setTarget} />
      {addGoal.error ? <Notice danger>{addGoal.error.message}</Notice> : null}
      <Action title={addGoal.isPending ? 'Saving…' : 'Create goal'} disabled={addGoal.isPending || numberOrNull(target) === null || Number(target) <= 0} onPress={() => addGoal.mutate()} />
    </View>
    <SectionTitle>Weight check-ins</SectionTitle>
    <LoadState loading={measurements.isPending} error={measurements.error} retry={() => void measurements.refetch()} />
    {measurements.data?.filter(item => item.type === 'WEIGHT').slice(0, 5).map(item => <InfoCard key={item.id} title={`${item.measured_value} ${item.unit}`} detail={item.measured_on} />)}
    <View style={{ gap: 12 }}>
      <Field label="Current weight (kg)" placeholder="e.g. 72.5" keyboardType="decimal-pad" value={measurement} onChangeText={setMeasurement} />
      {addMeasurement.error ? <Notice danger>{addMeasurement.error.message}</Notice> : null}
      <Action title={addMeasurement.isPending ? 'Saving…' : 'Save measurement'} disabled={addMeasurement.isPending || numberOrNull(measurement) === null || Number(measurement) <= 0} onPress={() => addMeasurement.mutate()} />
    </View>
    <SectionTitle>Progress photos</SectionTitle>
    <Text style={{ color: palette.muted, marginBottom: 14 }}>Photos are private to you and coaches you authorize.</Text>
    <LoadState loading={photos.isPending} error={photos.error} empty={!photos.isPending && photos.data?.length === 0} retry={() => void photos.refetch()} />
    {photos.data?.map(photo => <View key={photo.id} style={{ gap: 10, marginBottom: 18 }}>
      {token ? <Image source={{ uri: apiUrl(`/me/progress-photos/${photo.id}/download`), headers: { Authorization: `Bearer ${token}` } }} cachePolicy="none" contentFit="cover" style={{ width: '100%', height: 260 }} /> : null}
      <Text style={{ color: palette.muted }}>{photo.taken_on}</Text>
      <Action title="Delete photo" variant="outline" disabled={deletePhoto.isPending} onPress={() => Alert.alert('Delete photo?', 'This photo will be removed from your progress history.', [{ text: 'Cancel', style: 'cancel' }, { text: 'Delete', style: 'destructive', onPress: () => deletePhoto.mutate(photo.id) }])} />
    </View>)}
    {addPhoto.error ? <Notice danger>{addPhoto.error.message}</Notice> : null}
    {deletePhoto.error ? <Notice danger>{deletePhoto.error.message}</Notice> : null}
    <Action title={addPhoto.isPending ? 'Uploading…' : 'Add progress photo'} disabled={addPhoto.isPending} onPress={() => addPhoto.mutate()} />
  </Screen>;
}

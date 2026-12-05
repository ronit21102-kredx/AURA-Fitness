import { useState } from 'react';
import { router } from 'expo-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { View } from 'react-native';
import { useSession } from '../lib/session';
import { Action, Field, Notice, palette, Screen } from '../components/aura';
import { Text } from '../components/ui/text';
import { LoadState, SectionTitle } from '../components/feature';
import { numberOrNull } from '../lib/fitness';

type FitnessProfile = { height_cm?: number; fitness_level?: string; equipment?: string; preferences?: string };

export default function Profile() {
  const { account, request, signOut } = useSession();
  const queryClient = useQueryClient();
  const [height, setHeight] = useState('');
  const [level, setLevel] = useState('');
  const [equipment, setEquipment] = useState('');
  const [preferences, setPreferences] = useState('');
  const profile = useQuery({ queryKey: ['fitness-profile', account?.id], queryFn: () => request<FitnessProfile>('/me/fitness-profile') });
  const save = useMutation({ mutationFn: () => request('/me/fitness-profile', { method: 'PATCH', body: JSON.stringify({
    ...(height.trim() ? { heightCm: Number(height) } : {}),
    ...(level.trim() ? { fitnessLevel: level.trim() } : {}),
    ...(equipment.trim() ? { equipment: equipment.trim() } : {}),
    ...(preferences.trim() ? { preferences: preferences.trim() } : {}),
  }) }), onSuccess: async () => { await queryClient.invalidateQueries({ queryKey: ['fitness-profile'] }); } });
  return <Screen>
    <View style={{ marginBottom: 20 }}><Action title="Back to app" variant="outline" onPress={() => router.replace('/today')} /></View>
    <Text style={{ color: palette.muted, fontSize: 11, fontWeight: '600', letterSpacing: 2.3 }}>YOUR ACCOUNT</Text>
    <Text style={{ color: palette.text, fontSize: 42, fontWeight: '400', marginTop: 10, marginBottom: 28 }}>Profile</Text>
    <View style={{ paddingVertical: 24, borderTopWidth: 1, borderBottomWidth: 1, borderColor: palette.border, gap: 8, marginBottom: 24 }}>
      <Text style={{ color: palette.text, fontSize: 24, fontWeight: '500' }}>{account?.display_name || 'AURA member'}</Text>
      <Text style={{ color: palette.muted, fontSize: 15 }}>{account?.email}</Text>
    </View>
    <SectionTitle>Fitness profile</SectionTitle>
    <LoadState loading={profile.isPending} error={profile.error} retry={() => void profile.refetch()} />
    {profile.data ? <Text style={{ color: palette.muted, marginBottom: 16 }}>Height: {profile.data.height_cm ?? '—'} cm · Level: {profile.data.fitness_level || 'Not set'}</Text> : null}
    <View style={{ gap: 12, marginBottom: 26 }}>
      <Field label="Height (cm)" placeholder={String(profile.data?.height_cm || 'e.g. 175')} keyboardType="decimal-pad" value={height} onChangeText={setHeight} />
      <Field label="Fitness level" placeholder={profile.data?.fitness_level || 'Beginner, intermediate, or advanced'} value={level} onChangeText={setLevel} />
      <Field label="Equipment" placeholder={profile.data?.equipment || 'e.g. dumbbells, yoga mat'} value={equipment} onChangeText={setEquipment} />
      <Field label="Preferences" placeholder={profile.data?.preferences || 'Your training preferences'} value={preferences} onChangeText={setPreferences} />
      {save.error ? <Notice danger>{save.error.message}</Notice> : null}
      {save.isSuccess ? <Notice>Profile saved.</Notice> : null}
      <Action title={save.isPending ? 'Saving…' : 'Save profile'} disabled={save.isPending || (!!height.trim() && (numberOrNull(height) === null || Number(height) < 50 || Number(height) > 300))} onPress={() => save.mutate()} />
    </View>
    <Action title="Sign out" variant="outline" onPress={() => void signOut()} />
  </Screen>;
}

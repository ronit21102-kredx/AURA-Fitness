import { useQuery } from '@tanstack/react-query';
import { router } from 'expo-router';
import { Image } from 'expo-image';
import { ActivityIndicator, Pressable, View } from 'react-native';
import { useSession } from '../../lib/session';
import { Action, palette, Screen } from '../../components/aura';
import { localDate } from '../../lib/fitness';
import { PageTitle, SectionTitle } from '../../components/feature';
import { Text } from '../../components/ui/text';

type Dashboard = { scheduledWorkouts: number; completedWorkouts: number;
  mealLogs: number; waterMl: number; measurements: number };

export default function Today() {
  const { account, token, request } = useSession();
  const date = localDate();
  const { data, error, isPending, refetch } = useQuery({
    queryKey: ['dashboard', account?.id, date],
    queryFn: () => request<Dashboard>(`/me/dashboard?from=${date}&to=${date}`),
    enabled: !!token,
    retry: false,
  });
  const scheduled = data?.scheduledWorkouts ?? 0;
  const completed = data?.completedWorkouts ?? 0;
  const progress = scheduled > 0 ? Math.min(100, Math.round(completed / scheduled * 100)) : 0;

  return <Screen>
    <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginBottom: 27 }}>
      <Text style={{ color: palette.text, fontSize: 26, fontWeight: '500', letterSpacing: 6 }}>AURA</Text>
      <Pressable accessibilityRole="button" accessibilityLabel="Open profile" onPress={() => router.push('/profile')} style={{ minHeight: 44, justifyContent: 'center' }}>
        <Text style={{ color: palette.text, fontSize: 11, fontWeight: '600', letterSpacing: 1.5 }}>PROFILE ↗</Text>
      </Pressable>
    </View>
    <Image source={require('../../../assets/images/editorial/aura-training.jpg')} contentFit="cover" contentPosition="top" accessibilityLabel="Athlete stretching in a quiet studio" style={{ width: '100%', height: 330, backgroundColor: palette.soft }} />
    <View style={{ flexDirection: 'row', justifyContent: 'space-between', marginTop: 12 }}>
      <Text style={{ color: palette.muted, fontSize: 10, fontWeight: '600', letterSpacing: 2 }}>THE DAILY EDIT</Text>
      <Text style={{ color: palette.muted, fontSize: 10, fontWeight: '600', letterSpacing: 1 }}>{date}</Text>
    </View>
    <View style={{ marginTop: 30 }}><PageTitle eyebrow="MOVE WITH INTENTION" title="Today, in motion." subtitle={`Welcome back, ${account?.display_name || 'there'}. Your day starts here.`} /></View>
    {isPending ? <ActivityIndicator color={palette.accent} style={{ marginVertical: 30 }} /> : error ? <View style={{ gap: 16 }}>
      <Text accessibilityRole="alert" style={{ color: palette.danger }}>Your daily summary is unavailable. {error.message}</Text>
      <Action title="Try again" onPress={() => void refetch()} />
    </View> : <>
      <SectionTitle>Training</SectionTitle>
      <View style={{ borderTopWidth: 1, borderColor: palette.border, paddingTop: 18 }}>
        <View style={{ flexDirection: 'row', alignItems: 'baseline', gap: 9 }}>
          <Text style={{ color: palette.text, fontSize: 55, fontWeight: '300' }}>{completed}</Text>
          <Text style={{ color: palette.muted, fontSize: 16 }}>of {scheduled} sessions completed</Text>
        </View>
        <View accessibilityLabel={`${progress}% of scheduled workouts complete`} style={{ height: 3, backgroundColor: palette.border, marginTop: 18 }}>
          <View style={{ width: `${progress}%`, height: 3, backgroundColor: palette.text }} />
        </View>
        <Text style={{ color: palette.muted, fontSize: 13, marginTop: 11 }}>{scheduled === 0 ? 'No workout scheduled today.' : `${progress}% complete today`}</Text>
      </View>
      <View style={{ marginTop: 20 }}><Action title="View workouts" onPress={() => router.push('/workouts')} /></View>
      <SectionTitle>Daily rituals</SectionTitle>
      <View style={{ flexDirection: 'row', borderTopWidth: 1, borderBottomWidth: 1, borderColor: palette.border, paddingVertical: 20 }}>
        <View style={{ flex: 1, borderRightWidth: 1, borderColor: palette.border }}>
          <Text style={{ color: palette.muted, fontSize: 11, letterSpacing: 1.4 }}>MEALS LOGGED</Text>
          <Text style={{ color: palette.text, fontSize: 34, fontWeight: '300', marginTop: 7 }}>{data?.mealLogs ?? 0}</Text>
        </View>
        <View style={{ flex: 1, paddingLeft: 22 }}>
          <Text style={{ color: palette.muted, fontSize: 11, letterSpacing: 1.4 }}>WATER</Text>
          <Text style={{ color: palette.text, fontSize: 34, fontWeight: '300', marginTop: 7 }}>{((data?.waterMl ?? 0) / 1000).toFixed(1)}<Text style={{ fontSize: 17 }}> L</Text></Text>
        </View>
      </View>
    </>}
  </Screen>;
}

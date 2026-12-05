import { Tabs } from 'expo-router';
import { palette } from '../../components/aura';

export default function AppTabs() {
  return <Tabs screenOptions={{ headerShown: false, tabBarIcon: () => null, tabBarIconStyle: { display: 'none' }, tabBarActiveTintColor: palette.accent, tabBarInactiveTintColor: palette.muted, tabBarLabelStyle: { fontSize: 11, fontWeight: '600', letterSpacing: 0.5 }, tabBarStyle: { backgroundColor: palette.background, borderTopColor: palette.border, height: 58, paddingTop: 4 } }}>
    <Tabs.Screen name="today" options={{ title: 'Today' }} />
    <Tabs.Screen name="workouts" options={{ title: 'Train' }} />
    <Tabs.Screen name="journal" options={{ title: 'Journal' }} />
    <Tabs.Screen name="progress" options={{ title: 'Progress' }} />
    <Tabs.Screen name="coach" options={{ title: 'Coach' }} />
  </Tabs>;
}

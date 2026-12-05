import { Stack } from 'expo-router';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ActivityIndicator, View } from 'react-native';
import { SessionProvider, useSession } from '../lib/session';

import { GluestackUIProvider } from '../components/ui/gluestack-ui-provider';
import '../../global.css';
import { GestureHandlerRootView } from 'react-native-gesture-handler';
import { palette } from '../components/aura';

const queryClient = new QueryClient();

function Routes() {
  const { token, loading } = useSession();
  if (loading) return <View style={{ flex: 1, justifyContent: 'center', backgroundColor: palette.background }}><ActivityIndicator color={palette.accent} /></View>;
  return <Stack screenOptions={{ headerShown: false }}>
    <Stack.Screen name="index" />
    <Stack.Protected guard={!token}>
      <Stack.Screen name="(auth)" />
    </Stack.Protected>
    <Stack.Protected guard={!!token}>
      <Stack.Screen name="(app)" />
      <Stack.Screen name="trainer" />
      <Stack.Screen name="profile" />
    </Stack.Protected>
  </Stack>;
}

export default function RootLayout() {
  return <GestureHandlerRootView style={{ flex: 1 }}>
    <GluestackUIProvider mode="light">
      <QueryClientProvider client={queryClient}>
        <SessionProvider><Routes /></SessionProvider>
      </QueryClientProvider>
    </GluestackUIProvider>
  </GestureHandlerRootView>;
}

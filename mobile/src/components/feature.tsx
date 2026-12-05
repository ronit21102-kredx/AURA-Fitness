import type { ReactNode } from 'react';
import { ActivityIndicator, Pressable, View } from 'react-native';
import { palette } from './aura';
import { Text } from './ui/text';

export function PageTitle({ eyebrow, title, subtitle }: { eyebrow: string; title: string; subtitle?: string }) {
  return <View style={{ marginBottom: 34 }}>
    <Text style={{ color: palette.muted, fontSize: 11, fontWeight: '600', letterSpacing: 2.3 }}>{eyebrow.toUpperCase()}</Text>
    <Text style={{ color: palette.text, fontSize: 42, fontWeight: '400', letterSpacing: -1.7, marginTop: 10 }}>{title}</Text>
    {subtitle ? <Text style={{ color: palette.muted, fontSize: 15, marginTop: 8 }}>{subtitle}</Text> : null}
  </View>;
}

export function SectionTitle({ children }: { children: ReactNode }) {
  return <Text style={{ color: palette.text, fontSize: 22, fontWeight: '400', letterSpacing: -0.5, marginTop: 34, marginBottom: 14 }}>{children}</Text>;
}

export function InfoCard({ title, detail, onPress, accent }: { title: string; detail?: string; onPress?: () => void; accent?: string }) {
  const content = <View style={{ borderBottomWidth: 1, borderBottomColor: palette.border, paddingVertical: 17, gap: 5, minHeight: 64 }}>
    <Text style={{ color: accent || palette.text, fontSize: 17, fontWeight: '500' }}>{title}</Text>
    {detail ? <Text style={{ color: palette.muted, fontSize: 13 }}>{detail}</Text> : null}
  </View>;
  return onPress ? <Pressable accessibilityRole="button" accessibilityLabel={[title, detail].filter(Boolean).join(', ')} onPress={onPress}>{content}</Pressable> : content;
}

export function LoadState({ loading, error, empty, retry }: { loading?: boolean; error?: Error | null; empty?: boolean; retry?: () => void }) {
  if (loading) return <ActivityIndicator color={palette.accent} style={{ marginVertical: 24 }} />;
  if (error) return <InfoCard title="Could not load this section. Tap to retry." detail={error.message} onPress={retry} accent={palette.danger} />;
  if (empty) return <InfoCard title="Nothing here yet" detail="Your new activity will appear here." />;
  return null;
}

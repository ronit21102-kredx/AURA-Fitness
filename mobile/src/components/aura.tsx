import type { ReactNode } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Button, ButtonText } from './ui/button';
import { Input, InputField } from './ui/input';
import { Text } from './ui/text';

export const palette = {
  background: '#F8F7F4', card: '#F8F7F4', accent: '#171717',
  text: '#171717', muted: '#6F6D68', border: '#D8D6D0', danger: '#A33A32',
  white: '#FFFFFF', soft: '#EFEEE9',
};

export function Screen({ children, centered = false }: { children: ReactNode; centered?: boolean }) {
  return <SafeAreaView style={{ flex: 1, backgroundColor: palette.background }}>
    <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView contentContainerStyle={{ flexGrow: 1, paddingHorizontal: 24, paddingTop: 26, paddingBottom: 50, justifyContent: centered ? 'center' : undefined }} keyboardShouldPersistTaps="handled">
        <View style={{ width: '100%', maxWidth: 520, alignSelf: 'center' }}>{children}</View>
      </ScrollView>
    </KeyboardAvoidingView>
  </SafeAreaView>;
}

export function Brand() {
  return <View style={{ marginBottom: 42 }}>
    <Text style={{ color: palette.text, fontSize: 32, fontWeight: '500', letterSpacing: 7 }}>AURA</Text>
    <Text style={{ color: palette.muted, fontSize: 10, fontWeight: '600', letterSpacing: 3, marginTop: 3 }}>FITNESS & LIFESTYLE</Text>
  </View>;
}

type FieldProps = React.ComponentProps<typeof InputField> & { label: string };
export function Field({ label, ...props }: FieldProps) {
  return <View style={{ gap: 8 }}>
    <Text style={{ color: palette.text, fontWeight: '600', fontSize: 12, letterSpacing: 1.2, textTransform: 'uppercase' }}>{label}</Text>
    <Input className="h-14 rounded-none bg-background border-border px-3">
      <InputField {...props} accessibilityLabel={label} className="text-base text-foreground" />
    </Input>
  </View>;
}

export function Action({ title, onPress, disabled = false, variant = 'default' }: {
  title: string; onPress: () => void; disabled?: boolean; variant?: 'default' | 'outline';
}) {
  return <Button variant={variant} className="h-14 rounded-none" onPress={onPress} disabled={disabled} accessibilityLabel={title}>
    <ButtonText className="text-sm font-semibold tracking-widest uppercase">{title}</ButtonText>
  </Button>;
}

export function Notice({ children, danger = false }: { children: ReactNode; danger?: boolean }) {
  return <Text accessibilityRole={danger ? 'alert' : undefined} style={{ color: danger ? palette.danger : palette.accent }}>{children}</Text>;
}

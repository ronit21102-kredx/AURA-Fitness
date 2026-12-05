import { useState } from 'react';
import { Link, router } from 'expo-router';
import { View } from 'react-native';
import { api } from '../../lib/api';
import { Action, Brand, Field, Notice, palette, Screen } from '../../components/aura';
import { Text } from '../../components/ui/text';

export default function VerifyEmail() {
  const [verificationToken, setVerificationToken] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit() {
    if (busy) return;
    setBusy(true);
    setError('');
    try {
      await api('/auth/verify-email', {
        method: 'POST', body: JSON.stringify({ token: verificationToken.trim() }),
      });
      router.replace('/sign-in');
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Verification failed'); }
    finally { setBusy(false); }
  }

  return <Screen centered>
    <Brand />
    <Text style={{ color: palette.text, fontSize: 38, fontWeight: '400' }}>One more step.</Text>
    <Text style={{ color: palette.muted, fontSize: 16, marginTop: 10, marginBottom: 32 }}>Enter the verification token sent to your email.</Text>
    <View style={{ gap: 20 }}>
      <Field label="Verification token" placeholder="Paste your token" autoCapitalize="none" autoCorrect={false} value={verificationToken} onChangeText={setVerificationToken} />
      {error ? <Notice danger>{error}</Notice> : null}
      <Action title={busy ? 'Verifying…' : 'Verify email'} disabled={busy || !verificationToken.trim()} onPress={() => void submit()} />
    </View>
    <Link href="/sign-in" style={{ color: palette.accent, textAlign: 'center', marginTop: 32 }}>Back to sign in</Link>
  </Screen>;
}

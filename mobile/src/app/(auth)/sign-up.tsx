import { useState } from 'react';
import { Link, router } from 'expo-router';
import { View } from 'react-native';
import { api } from '../../lib/api';
import { Action, Brand, Field, Notice, palette, Screen } from '../../components/aura';
import { Text } from '../../components/ui/text';

export default function SignUp() {
  const [displayName, setDisplayName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit() {
    if (busy) return;
    setBusy(true);
    setMessage('');
    try {
      const result = await api<{ verificationToken?: string }>('/auth/signup', {
        method: 'POST', body: JSON.stringify({ displayName, email: email.trim(), password }),
      });
      if (result.verificationToken) {
        setMessage(`Local verification token: ${result.verificationToken}`);
      } else {
        router.replace('/verify-email');
      }
    } catch (cause) { setMessage(cause instanceof Error ? cause.message : 'Signup failed'); }
    finally { setBusy(false); }
  }

  return <Screen centered>
    <Brand />
    <Text style={{ color: palette.text, fontSize: 38, fontWeight: '400' }}>Build your momentum.</Text>
    <Text style={{ color: palette.muted, fontSize: 16, marginTop: 10, marginBottom: 30 }}>Create your account to make every day count.</Text>
    <View style={{ gap: 18 }}>
      <Field label="Your name" placeholder="How should we call you?" autoComplete="name" value={displayName} onChangeText={setDisplayName} />
      <Field label="Email address" placeholder="you@example.com" autoCapitalize="none" keyboardType="email-address" autoComplete="email" value={email} onChangeText={setEmail} />
      <Field label="Password" placeholder="At least 12 characters" secureTextEntry autoComplete="new-password" value={password} onChangeText={setPassword} />
      {message ? <Notice danger={!message.startsWith('Local verification token')}>{message}</Notice> : null}
      <View style={{ marginTop: 8 }}><Action title={busy ? 'Creating account…' : 'Create account'} disabled={busy || !displayName.trim() || !email.trim() || password.length < 12} onPress={() => void submit()} /></View>
    </View>
    <Link href="/verify-email" style={{ color: palette.accent, textAlign: 'center', marginTop: 28 }}>Continue to verification</Link>
    <Link href="/sign-in" style={{ color: palette.muted, textAlign: 'center', marginTop: 18 }}>Back to sign in</Link>
  </Screen>;
}

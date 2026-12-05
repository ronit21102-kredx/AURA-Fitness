import { useState } from 'react';
import { Link } from 'expo-router';
import { View } from 'react-native';
import { Action, Brand, Field, Notice, palette, Screen } from '../../components/aura';
import { Text } from '../../components/ui/text';
import { useSession } from '../../lib/session';

export default function SignIn() {
  const { signIn, signInDemo } = useSession();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [demoError, setDemoError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit() {
    if (busy) return;
    setBusy(true);
    setError('');
    try { await signIn(email, password); }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'Sign in failed'); }
    finally { setBusy(false); }
  }

  async function openDemo(role: 'client' | 'trainer') {
    if (busy) return;
    setBusy(true);
    setDemoError('');
    try { await signInDemo(role); }
    catch (cause) { setDemoError(cause instanceof Error ? cause.message : 'Preview access failed'); }
    finally { setBusy(false); }
  }

  return <Screen centered>
    <Brand />
    <Text style={{ color: palette.text, fontSize: 38, fontWeight: '400' }}>{__DEV__ ? 'Explore AURA.' : 'Welcome back.'}</Text>
    <Text style={{ color: palette.muted, fontSize: 16, marginTop: 10, marginBottom: 28 }}>Your stronger days start here.</Text>
    {__DEV__ ? <View style={{ gap: 14, paddingVertical: 20, borderTopWidth: 1, borderBottomWidth: 1, borderColor: palette.border }}>
      <Text style={{ color: palette.accent, fontSize: 12, fontWeight: '800', letterSpacing: 2 }}>QUICK PREVIEW</Text>
      <Text style={{ color: palette.text, fontSize: 20, fontWeight: '700' }}>Choose how to explore</Text>
      <Action title={busy ? 'Opening preview…' : 'Preview as client'} disabled={busy} onPress={() => void openDemo('client')} />
      <Action title="Preview as trainer" variant="outline" disabled={busy} onPress={() => void openDemo('trainer')} />
      {demoError ? <Notice danger>{demoError}</Notice> : null}
    </View> : null}
    <View style={{ gap: 18, marginTop: __DEV__ ? 30 : 0 }}>
      {__DEV__ ? <Text style={{ color: palette.muted, textAlign: 'center', fontSize: 13, fontWeight: '700', letterSpacing: 1 }}>OR SIGN IN TO YOUR ACCOUNT</Text> : null}
      <Field label="Email address" placeholder="you@example.com" autoCapitalize="none" keyboardType="email-address" autoComplete="email" value={email} onChangeText={setEmail} />
      <Field label="Password" placeholder="Enter your password" secureTextEntry autoComplete="password" value={password} onChangeText={setPassword} onSubmitEditing={() => void submit()} />
      {error ? <Notice danger>{error}</Notice> : null}
      <View style={{ marginTop: 8 }}><Action title={busy ? 'Signing in…' : 'Sign in'} disabled={busy || !email.trim() || !password} onPress={() => void submit()} /></View>
    </View>
    <View style={{ flexDirection: 'row', justifyContent: 'center', gap: 5, marginTop: 32 }}>
      <Text style={{ color: palette.muted }}>New to AURA?</Text>
      <Link href="/sign-up" style={{ color: palette.accent, fontWeight: '700' }}>Create account</Link>
    </View>
    <Link href="/verify-email" style={{ color: palette.muted, textAlign: 'center', marginTop: 20 }}>Verify your email</Link>
  </Screen>;
}

import { Redirect } from 'expo-router';
import { useSession } from '../lib/session';

export default function Index() {
  const { token } = useSession();
  return <Redirect href={token ? '/today' : '/sign-in'} />;
}

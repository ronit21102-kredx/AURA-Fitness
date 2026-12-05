import { router } from 'expo-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { View } from 'react-native';
import { Action, Notice, palette, Screen } from '../../components/aura';
import { InfoCard, LoadState, PageTitle, SectionTitle } from '../../components/feature';
import { Text } from '../../components/ui/text';
import { readableScopes, scopes, type Relationship } from '../../lib/fitness';
import { useSession } from '../../lib/session';

export default function Coach() {
  const { account, request } = useSession();
  const queryClient = useQueryClient();
  const invitations = useQuery({ queryKey: ['invitations', account?.id], queryFn: () => request<Relationship[]>('/me/coaching-invitations') });
  const relationships = useQuery({ queryKey: ['relationships', account?.id], queryFn: () => request<Relationship[]>('/me/coaching-relationships') });
  const respond = useMutation({
    mutationFn: ({ id, action }: { id: string; action: 'accept' | 'reject' | 'revoke' }) => request(`/me/${action === 'revoke' ? 'coaching-relationships' : 'coaching-invitations'}/${id}/${action}`, { method: 'POST', body: '{}' }),
    onSuccess: async () => { queryClient.removeQueries({ queryKey: ['trainer-client'] }); await queryClient.invalidateQueries(); },
  });
  const active = relationships.data?.filter(item => item.status === 'ACTIVE' && item.client_account_id === account?.id) ?? [];

  return <Screen>
    <PageTitle eyebrow="Coaching" title="Your coach" subtitle="Stay connected and in control of your data." />
    <LoadState loading={invitations.isPending || relationships.isPending} error={invitations.error || relationships.error} retry={() => { void invitations.refetch(); void relationships.refetch(); }} />
    {active.length ? active.map(item => <View key={item.id} style={{ gap: 10, marginBottom: 20 }}>
      <InfoCard title={item.trainer_name || 'Your trainer'} detail={item.trainer_email || 'Active coaching relationship'} />
      <Text style={{ color: palette.muted }}>Shared access: {readableScopes(scopes(item))}</Text>
      <Action title="Revoke access" variant="outline" disabled={respond.isPending} onPress={() => respond.mutate({ id: item.id, action: 'revoke' })} />
    </View>) : <InfoCard title="No active coach" detail="An invitation from your trainer will appear below." />}
    <SectionTitle>Invitations</SectionTitle>
    {invitations.data?.length === 0 ? <InfoCard title="No pending invitations" /> : null}
    {invitations.data?.map(item => <View key={item.id} style={{ gap: 10, marginBottom: 18 }}>
      <InfoCard title={item.trainer_name || item.trainer_email || 'Trainer invitation'} detail={`Wants access to: ${readableScopes(scopes(item))}`} />
      <Action title="Accept invitation" disabled={respond.isPending || active.length > 0} onPress={() => respond.mutate({ id: item.id, action: 'accept' })} />
      <Action title="Decline" variant="outline" disabled={respond.isPending} onPress={() => respond.mutate({ id: item.id, action: 'reject' })} />
    </View>)}
    {respond.error ? <Notice danger>{respond.error.message}</Notice> : null}
    <SectionTitle>For trainers</SectionTitle>
    <InfoCard title="Trainer workspace" detail="Manage clients, plans, and workout reviews." onPress={() => router.push('/trainer')} accent={palette.accent} />
  </Screen>;
}

import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pressable, View } from 'react-native';
import { Action, Field, Notice, palette, Screen } from '../../components/aura';
import { InfoCard, LoadState, PageTitle, SectionTitle } from '../../components/feature';
import { Text } from '../../components/ui/text';
import { localDate, numberOrNull, timeZone, type MealLog, type NutritionAssignment, type WaterIntake } from '../../lib/fitness';
import { useSession } from '../../lib/session';

export default function Journal() {
  const { account, request } = useSession();
  const queryClient = useQueryClient();
  const [mealName, setMealName] = useState('');
  const [mealType, setMealType] = useState('LUNCH');
  const [kcal, setKcal] = useState('');
  const today = localDate();
  const meals = useQuery({ queryKey: ['meals', account?.id], queryFn: () => request<MealLog[]>('/me/meal-logs?limit=30') });
  const water = useQuery({ queryKey: ['water', account?.id, today], queryFn: () => request<WaterIntake[]>(`/me/water-intakes?date=${today}`) });
  const plan = useQuery({ queryKey: ['nutrition-assignments', account?.id, today], queryFn: () => request<NutritionAssignment[]>(`/me/nutrition-assignments?date=${today}`) });
  const addWater = useMutation({
    mutationFn: () => request('/me/water-intakes', { method: 'POST', body: JSON.stringify({ consumedAt: new Date().toISOString(), timezoneId: timeZone(), volumeMl: 250 }) }),
    onSuccess: async () => { await queryClient.invalidateQueries({ queryKey: ['water'] }); await queryClient.invalidateQueries({ queryKey: ['dashboard'] }); },
  });
  const addMeal = useMutation({
    mutationFn: () => request('/me/meal-logs', { method: 'POST', body: JSON.stringify({ eatenAt: new Date().toISOString(), timezoneId: timeZone(), mealType, items: [{ name: mealName.trim(), ...(kcal.trim() ? { kcal: Number(kcal) } : {}) }] }) }),
    onSuccess: async () => { setMealName(''); setKcal(''); await queryClient.invalidateQueries({ queryKey: ['meals'] }); await queryClient.invalidateQueries({ queryKey: ['dashboard'] }); },
  });
  const todayMeals = meals.data?.filter(meal => meal.eaten_at?.slice(0, 10) === today || new Date(meal.eaten_at).toLocaleDateString() === new Date().toLocaleDateString()) ?? [];
  const waterMl = water.data?.reduce((sum, item) => sum + Number(item.volume_ml || 0), 0) ?? 0;
  const target = plan.data?.[0]?.revision?.content;

  return <Screen>
    <PageTitle eyebrow="Daily rituals" title="Nutrition" subtitle="Small choices add up." />
    <LoadState loading={plan.isPending} error={plan.error} retry={() => void plan.refetch()} />
    {target ? <InfoCard title="Daily plan" detail={[target.dailyKcal && `${target.dailyKcal} kcal`, target.proteinG && `${target.proteinG} g protein`, target.waterMl && `${target.waterMl} ml water`].filter(Boolean).join(' · ')} /> : null}
    <SectionTitle>Water</SectionTitle>
    <View style={{ borderTopWidth: 1, borderBottomWidth: 1, borderColor: palette.border, paddingVertical: 19, marginBottom: 18 }}>
      <Text style={{ color: palette.text, fontSize: 48, fontWeight: '300' }}>{(waterMl / 1000).toFixed(2)}<Text style={{ fontSize: 20 }}> L</Text></Text>
      <Text style={{ color: palette.muted, fontSize: 13 }}>{target?.waterMl ? `${Math.max(0, target.waterMl - waterMl)} ml to reach your plan` : 'Track each glass as you go.'}</Text>
      {target?.waterMl ? <View style={{ height: 3, backgroundColor: palette.border, marginTop: 18 }}><View style={{ height: 3, width: `${Math.min(100, waterMl / target.waterMl * 100)}%`, backgroundColor: palette.text }} /></View> : null}
    </View>
    <LoadState loading={water.isPending} error={water.error} retry={() => void water.refetch()} />
    {addWater.error ? <Notice danger>{addWater.error.message}</Notice> : null}
    <Action title={addWater.isPending ? 'Adding…' : 'Add 250 ml water'} disabled={addWater.isPending} onPress={() => addWater.mutate()} />
    <SectionTitle>Log a meal</SectionTitle>
    <View style={{ gap: 14 }}>
      <Text style={{ color: palette.text, fontWeight: '600', fontSize: 12, letterSpacing: 1.2 }}>MEAL TYPE</Text>
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
        {['BREAKFAST', 'LUNCH', 'DINNER', 'SNACK'].map(type => <Pressable key={type} accessibilityRole="button" accessibilityState={{ selected: mealType === type }} onPress={() => setMealType(type)} style={{ minHeight: 44, paddingHorizontal: 12, justifyContent: 'center', borderWidth: 1, borderColor: mealType === type ? palette.text : palette.border, backgroundColor: mealType === type ? palette.text : palette.background }}>
          <Text style={{ color: mealType === type ? palette.white : palette.text, fontSize: 11, fontWeight: '600', letterSpacing: 0.5 }}>{type}</Text>
        </Pressable>)}
      </View>
      <Field label="What did you eat?" placeholder="e.g. Oats and fruit" value={mealName} onChangeText={setMealName} />
      <Field label="Calories (optional)" placeholder="kcal" keyboardType="numeric" value={kcal} onChangeText={setKcal} />
      {addMeal.error ? <Notice danger>{addMeal.error.message}</Notice> : null}
      <Action title={addMeal.isPending ? 'Saving…' : 'Save meal'} disabled={addMeal.isPending || !mealName.trim() || !mealType.trim() || (kcal.trim().length > 0 && numberOrNull(kcal) === null)} onPress={() => addMeal.mutate()} />
    </View>
    <SectionTitle>Daily meals</SectionTitle>
    <LoadState loading={meals.isPending} error={meals.error} empty={!meals.isPending && todayMeals.length === 0} retry={() => void meals.refetch()} />
    {todayMeals.map(meal => <InfoCard key={meal.id} title={meal.items?.map(item => item.name).join(', ') || meal.meal_type} detail={`${meal.meal_type} · ${new Date(meal.eaten_at).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' })}`} />)}
    <Text style={{ color: palette.muted, fontSize: 12, marginTop: 14 }}>Entries sync with your account.</Text>
  </Screen>;
}

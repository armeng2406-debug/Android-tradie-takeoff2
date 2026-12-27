import React, { useMemo, useState } from 'react';
import { FlatList, ImageBackground, Pressable, StyleSheet, Text, View } from 'react-native';
import { Feather } from '@expo/vector-icons';
import { Redirect, useRouter } from 'expo-router';
import { getListProjectsQueryKey, useListProjects } from '@workspace/api-client-react';
import { useAuth } from '@/lib/auth';
import { useColors } from '@/hooks/useColors';
import { ActionButton, EmptyState, ErrorState, IconButton, LogoMark, Screen, SearchField, Skeleton, StatusPill, formatDate } from '@/components/FieldUI';

const tradeLabel: Record<string, string> = { plumbing: 'Plumbing', drainage: 'Drainage', stormwater: 'Stormwater', concrete: 'Concrete', general_construction: 'General construction', other: 'Other' };

export default function HomeScreen() {
  const colors = useColors();
  const router = useRouter();
  const { token, ready, signOut } = useAuth();
  const projects = useListProjects({ query: { enabled: ready && !!token, queryKey: getListProjectsQueryKey() } });
  const [search, setSearch] = useState('');
  const filtered = useMemo(() => (projects.data ?? []).filter((project) => `${project.name} ${project.clientName ?? ''} ${project.siteAddress ?? ''}`.toLowerCase().includes(search.toLowerCase())), [projects.data, search]);

  if (!ready) return <LoadingHome />;
  if (!token) return <Redirect href="/login" />;

  return (
    <Screen scroll={false} style={{ backgroundColor: colors.background }}>
      <View style={styles.homeLayout}>
        <ImageBackground source={require('../../assets/images/harbour-house-hero.jpg')} resizeMode="cover" imageStyle={styles.heroImage} style={styles.hero}>
          <View pointerEvents="none" style={styles.heroShade} />
          <View style={styles.header}>
            <LogoMark />
            <View style={styles.headerRight}>
              <View style={styles.liveDot}><View style={[styles.dot, { backgroundColor: colors.primary }]} /><Text style={[styles.liveText, { color: colors.foreground }]}>SYNCED</Text></View>
              <IconButton icon="log-out" label="Sign out" testID="sign-out" onPress={() => { signOut(); router.replace('/login'); }} />
            </View>
          </View>
          <View style={styles.greeting}>
            <Text style={[styles.kicker, { color: colors.primary }]}>YOUR WORKSPACE  /  01</Text>
            <Text style={[styles.title, { color: colors.foreground }]}>My projects.</Text>
            <Text style={[styles.subtitle, { color: colors.foreground }]}>Current work, traced back to the drawing.</Text>
          </View>
        </ImageBackground>
        <View style={styles.searchWrap}><SearchField value={search} onChangeText={setSearch} /></View>
        <View style={styles.sectionRow}><Text style={[styles.sectionLabel, { color: colors.foreground }]}>CURRENT WORK</Text><Text style={[styles.count, { color: colors.mutedForeground }]}>{projects.data?.length ?? 0} total</Text></View>
        {projects.isLoading ? <View style={styles.loadingList}><Skeleton height={84} /><Skeleton height={84} /></View> : projects.isError ? <ErrorState onRetry={() => projects.refetch()} /> : filtered.length === 0 ? <EmptyState icon={search ? 'search' : 'folder'} title={search ? 'No matching jobs' : 'No projects yet'} message={search ? 'Try a different project name or address.' : 'Projects assigned to you will appear here.'} /> : <FlatList style={styles.flatList} data={filtered} keyExtractor={(item) => item.id} renderItem={({ item }) => <ProjectCard project={item} onPress={() => router.push(`/project/${item.id}`)} />} contentContainerStyle={styles.list} showsVerticalScrollIndicator={false} />}
        <View style={styles.refreshWrap}><ActionButton label="Refresh project list" icon="refresh-cw" secondary onPress={() => projects.refetch()} testID="refresh-projects" loading={projects.isFetching} /></View>
      </View>
    </Screen>
  );
}

function ProjectCard({ project, onPress }: { project: any; onPress: () => void }) {
  const colors = useColors();
  return <Pressable testID={`project-card-${project.id}`} onPress={onPress} style={({ pressed }) => [styles.projectCard, { borderColor: colors.border, opacity: pressed ? 0.72 : 1 }]}>
    <View style={styles.cardTop}><StatusPill label={project.status} tone={project.status === 'active' ? 'orange' : 'neutral'} /><Text style={[styles.date, { color: colors.mutedForeground }]}>{formatDate(project.updatedAt)}</Text></View>
    <View style={styles.projectHeadline}><Text numberOfLines={1} style={[styles.projectName, { color: colors.foreground }]}>{project.name}</Text><Feather name="arrow-up-right" size={17} color={colors.primary} /></View>
    <View style={styles.addressRow}><Feather name="map-pin" size={12} color={colors.mutedForeground} /><Text numberOfLines={1} style={[styles.address, { color: colors.mutedForeground }]}>{project.siteAddress || 'Site address not set'}</Text></View>
    <View style={styles.cardBottom}><Text style={[styles.trade, { color: colors.primary }]}>{tradeLabel[project.trade] ?? project.trade}</Text><Text style={[styles.cost, { color: colors.foreground }]}>{formatCurrency(project.estimatedMaterialCost)}</Text></View>
  </Pressable>;
}

function LoadingHome() {
  const colors = useColors();
  return <Screen scroll={false}><View style={styles.header}><Skeleton width={34} height={34} /><Skeleton width={90} height={34} /></View><View style={{ marginTop: 50 }}><Skeleton width={120} height={11} /><Skeleton width={230} height={36} /><Skeleton width={180} height={17} /><View style={{ marginTop: 28 }}><Skeleton height={48} /><Skeleton height={124} /><Skeleton height={124} /></View></View><Text style={[styles.loadingCaption, { color: colors.mutedForeground }]}>Preparing your field desk…</Text></Screen>;
}

function formatCurrency(value: number) {
  return new Intl.NumberFormat('en-AU', { style: 'currency', currency: 'AUD', maximumFractionDigits: 0 }).format(value || 0);
}

const styles = StyleSheet.create({
  homeLayout: { flex: 1 },
  hero: { height: 298, marginHorizontal: -22, paddingHorizontal: 22, paddingTop: 2, paddingBottom: 18, justifyContent: 'space-between', overflow: 'hidden' },
  heroImage: { opacity: 0.9 },
  heroShade: { ...StyleSheet.absoluteFillObject, backgroundColor: 'rgba(8,10,12,0.48)' },
  header: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  headerRight: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  liveDot: { backgroundColor: 'transparent', flexDirection: 'row', alignItems: 'center', gap: 6, paddingHorizontal: 1, paddingVertical: 6 },
  dot: { width: 5, height: 5, borderRadius: 3 },
  liveText: { fontSize: 7, fontWeight: '600', letterSpacing: 1.1, fontFamily: 'monospace' },
  greeting: { marginTop: 35 },
  kicker: { fontSize: 8, fontWeight: '600', letterSpacing: 1.6, marginBottom: 9, fontFamily: 'monospace' },
  title: { fontFamily: 'serif', fontSize: 43, lineHeight: 47, fontWeight: '400', letterSpacing: -0.8 },
  subtitle: { fontSize: 11, marginTop: 7, lineHeight: 16 },
  searchWrap: { marginTop: 15 },
  sectionRow: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginTop: 20, marginBottom: 3, paddingTop: 9, borderTopWidth: 1, borderTopColor: '#39372F' },
  sectionLabel: { fontSize: 8, fontWeight: '600', letterSpacing: 1.4, fontFamily: 'monospace' },
  count: { fontSize: 9, fontFamily: 'monospace' },
  flatList: { flex: 1 },
  loadingList: { gap: 0, marginTop: 8 },
  list: { gap: 0, paddingBottom: 6 },
  projectCard: { borderBottomWidth: 1, borderTopWidth: 0, borderLeftWidth: 0, borderRightWidth: 0, borderRadius: 0, paddingVertical: 12, paddingHorizontal: 1 },
  cardTop: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  date: { fontSize: 8, fontFamily: 'monospace' },
  projectHeadline: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  projectName: { flex: 1, fontFamily: 'serif', fontSize: 22, lineHeight: 27, fontWeight: '400', marginTop: 8 },
  addressRow: { flexDirection: 'row', alignItems: 'center', gap: 6, marginTop: 4 },
  address: { fontSize: 10, flex: 1 },
  cardBottom: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginTop: 9 },
  trade: { fontSize: 7, fontWeight: '600', textTransform: 'uppercase', letterSpacing: 1.2 },
  cost: { fontFamily: 'monospace', fontSize: 9, fontWeight: '500' },
  refreshWrap: { marginTop: 8 },
  loadingCaption: { fontSize: 10, textAlign: 'center', marginTop: 20 },
});

import React from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { Feather } from '@expo/vector-icons';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useColors } from '@/hooks/useColors';

export const spacing = { xs: 6, sm: 10, md: 16, lg: 22, xl: 30 };

export function LogoMark({ compact = false }: { compact?: boolean }) {
  const colors = useColors();
  return (
    <View style={styles.logoRow}>
      <View style={[styles.logoBox, { borderColor: colors.primary }]}><Text style={[styles.logoGlyph, { color: colors.primary }]}>T</Text></View>
      {!compact && <Text style={[styles.logoType, { color: colors.foreground }]}>TRADIE\nTAKEOFF</Text>}
    </View>
  );
}

export function Screen({ children, scroll = true, style }: { children: React.ReactNode; scroll?: boolean; style?: any }) {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const Container = scroll ? ScrollView : View;
  const safeFill = [styles.fill, { paddingTop: Math.max(12, insets.top + 8), paddingBottom: Math.max(16, insets.bottom + 8) }];
  return (
    <View style={[styles.screen, { backgroundColor: colors.background }, style]}>
      <Container
        style={scroll ? styles.scroller : safeFill}
        contentContainerStyle={scroll ? [styles.content, { paddingTop: Math.max(14, insets.top + 8), paddingBottom: Math.max(32, insets.bottom + 16) }] : undefined}
        showsVerticalScrollIndicator={false}
        keyboardShouldPersistTaps="handled"
      >
        {children}
      </Container>
    </View>
  );
}

export function IconButton({ icon, onPress, label, testID, filled = false, disabled = false }: { icon: keyof typeof Feather.glyphMap; onPress: () => void; label: string; testID: string; filled?: boolean; disabled?: boolean }) {
  const colors = useColors();
  return (
    <Pressable testID={testID} accessibilityLabel={label} accessibilityRole="button" onPress={onPress} disabled={disabled}
      style={({ pressed }) => [styles.iconButton, { backgroundColor: filled ? colors.primary : 'transparent', borderColor: filled ? colors.primary : colors.border, opacity: disabled ? 0.4 : pressed ? 0.72 : 1, transform: [{ scale: pressed ? 0.96 : 1 }] }]}>
      <Feather name={icon} size={19} color={filled ? colors.primaryForeground : colors.foreground} />
    </Pressable>
  );
}

export function PageNavigation({ pageNumber, totalPages, onPrevious, onNext }: { pageNumber: number; totalPages: number; onPrevious: () => void; onNext: () => void }) {
  const colors = useColors();
  const onFirstPage = pageNumber <= 1;
  const onLastPage = pageNumber >= totalPages;
  return (
    <View style={styles.pageNavigation}>
      <IconButton icon="chevron-left" label={onFirstPage ? 'Previous page unavailable' : 'Previous page'} testID="previous-page" onPress={onPrevious} disabled={onFirstPage} />
      <View testID="page-indicator" style={[styles.pageIndicator, { backgroundColor: colors.card, borderColor: colors.border }]}>
        <Text style={[styles.pageIndicatorText, { color: colors.foreground }]}>{pageNumber} / {totalPages}</Text>
        <Text style={[styles.pageIndicatorLabel, { color: colors.mutedForeground }]}>SHEET</Text>
      </View>
      <IconButton icon="chevron-right" label={onLastPage ? 'Next page unavailable' : 'Next page'} testID="next-page" onPress={onNext} disabled={onLastPage} />
    </View>
  );
}

export function ActionButton({ label, onPress, icon, testID, secondary = false, loading = false }: { label: string; onPress: () => void; icon?: keyof typeof Feather.glyphMap; testID: string; secondary?: boolean; loading?: boolean }) {
  const colors = useColors();
  return (
    <Pressable testID={testID} accessibilityRole="button" onPress={onPress} disabled={loading}
      style={({ pressed }) => [styles.actionButton, { backgroundColor: secondary ? colors.card : colors.primary, borderColor: secondary ? colors.border : colors.primary, opacity: pressed ? 0.78 : loading ? 0.6 : 1, transform: [{ translateY: pressed ? 1 : 0 }] }]}>
      {loading ? <ActivityIndicator color={secondary ? colors.foreground : colors.primaryForeground} /> : icon && <Feather name={icon} size={17} color={secondary ? colors.foreground : colors.primaryForeground} />}
      <Text style={[styles.actionText, { color: secondary ? colors.foreground : colors.primaryForeground }]}>{label}</Text>
    </Pressable>
  );
}

export function SectionHeading({ eyebrow, title, action, onAction, testID }: { eyebrow?: string; title: string; action?: string; onAction?: () => void; testID?: string }) {
  const colors = useColors();
  return (
    <View style={styles.sectionHead}>
      <View>
        {eyebrow && <Text style={[styles.eyebrow, { color: colors.primary }]}>{eyebrow.toUpperCase()}</Text>}
        <Text style={[styles.sectionTitle, { color: colors.foreground }]}>{title}</Text>
      </View>
      {action && onAction && <Pressable testID={testID} onPress={onAction} hitSlop={8}><Text style={[styles.link, { color: colors.primary }]}>{action}</Text></Pressable>}
    </View>
  );
}

export function SearchField({ value, onChangeText, placeholder = 'Search projects' }: { value: string; onChangeText: (value: string) => void; placeholder?: string }) {
  const colors = useColors();
  return (
    <View style={[styles.search, { backgroundColor: 'transparent', borderColor: colors.border }]}> 
      <Feather name="search" size={18} color={colors.mutedForeground} />
      <TextInput testID="project-search" value={value} onChangeText={onChangeText} placeholder={placeholder} placeholderTextColor={colors.mutedForeground} style={[styles.searchInput, { color: colors.foreground }]} returnKeyType="search" />
      {!!value && <Pressable testID="clear-search" onPress={() => onChangeText('')}><Feather name="x-circle" size={17} color={colors.mutedForeground} /></Pressable>}
    </View>
  );
}

export function StatusPill({ label, tone = 'neutral' }: { label: string; tone?: 'neutral' | 'orange' | 'teal' | 'red' }) {
  const colors = useColors();
  const map = { neutral: colors.mutedForeground, orange: colors.primary, teal: colors.accentForeground, red: colors.destructive };
  const color = map[tone];
  return <View style={styles.pill}><View style={[styles.dot, { backgroundColor: color }]} /><Text style={[styles.pillText, { color }]}>{label}</Text></View>;
}

export function ErrorState({ onRetry, message = 'We could not load this area.' }: { onRetry: () => void; message?: string }) {
  const colors = useColors();
  return <View style={[styles.state, { backgroundColor: colors.card, borderColor: colors.border }]}><Feather name="alert-triangle" size={23} color={colors.primary} /><Text style={[styles.stateTitle, { color: colors.foreground }]}>Connection interrupted</Text><Text style={[styles.stateText, { color: colors.mutedForeground }]}>{message}</Text><ActionButton label="Try again" icon="refresh-cw" onPress={onRetry} testID="retry-button" secondary /></View>;
}

export function Skeleton({ width = '100%', height = 18 }: { width?: number | string; height?: number }) {
  const colors = useColors();
  return <View style={{ width: width as `${number}%` | number, height, borderRadius: 5, backgroundColor: colors.muted, marginBottom: 9 }} />;
}

export function EmptyState({ icon, title, message, action }: { icon: keyof typeof Feather.glyphMap; title: string; message: string; action?: React.ReactNode }) {
  const colors = useColors();
  return <View style={[styles.empty, { borderColor: colors.border, backgroundColor: colors.card }]}><View style={[styles.emptyIcon, { backgroundColor: colors.muted }]}><Feather name={icon} size={24} color={colors.primary} /></View><Text style={[styles.stateTitle, { color: colors.foreground }]}>{title}</Text><Text style={[styles.stateText, { color: colors.mutedForeground }]}>{message}</Text>{action}</View>;
}

export function formatDate(value?: string | null) {
  if (!value) return 'Not recorded';
  return new Intl.DateTimeFormat('en-AU', { day: 'numeric', month: 'short', year: 'numeric' }).format(new Date(value));
}

const styles = StyleSheet.create({
  screen: { flex: 1, overflow: 'hidden' },
  scroller: { flex: 1 },
  fill: { flex: 1, paddingHorizontal: 22 },
  content: { paddingHorizontal: 22, paddingBottom: 44 },
  logoRow: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  logoBox: { width: 36, height: 40, borderWidth: 1, borderRadius: 2, alignItems: 'center', justifyContent: 'center' },
  logoGlyph: { fontFamily: 'serif', fontSize: 26, fontWeight: '400', lineHeight: 30 },
  logoType: { fontSize: 9, fontWeight: '600', letterSpacing: 2, lineHeight: 13 },
  iconButton: { width: 42, height: 42, borderRadius: 99, borderWidth: 1, alignItems: 'center', justifyContent: 'center' },
  pageNavigation: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 12, marginBottom: 8 },
  pageIndicator: { minWidth: 82, height: 42, borderRadius: 2, borderWidth: 1, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 10 },
  pageIndicatorText: { fontSize: 11, fontWeight: '600', fontFamily: 'monospace' },
  pageIndicatorLabel: { fontSize: 7, fontWeight: '600', letterSpacing: 1.5, marginTop: 2 },
  actionButton: { minHeight: 44, borderRadius: 3, borderWidth: 1, paddingHorizontal: 15, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 9 },
  actionText: { fontSize: 12, fontWeight: '600', letterSpacing: 0.05 },
  eyebrow: { fontSize: 8, fontWeight: '600', letterSpacing: 1.6, marginBottom: 6, fontFamily: 'monospace' },
  sectionHead: { flexDirection: 'row', alignItems: 'flex-end', justifyContent: 'space-between', marginTop: 27, marginBottom: 12, paddingTop: 9, borderTopWidth: 1, borderTopColor: '#39372F' },
  sectionTitle: { fontSize: 24, lineHeight: 28, fontWeight: '400', fontFamily: 'serif', letterSpacing: -0.3 },
  link: { fontSize: 11, fontWeight: '600' },
  search: { height: 46, borderRadius: 2, borderWidth: 1, flexDirection: 'row', alignItems: 'center', paddingHorizontal: 12, gap: 9 },
  searchInput: { flex: 1, fontSize: 13, paddingVertical: 0 },
  pill: { alignSelf: 'flex-start', flexDirection: 'row', alignItems: 'center', gap: 6 },
  dot: { width: 5, height: 5, borderRadius: 3 },
  pillText: { fontSize: 8, fontWeight: '600', letterSpacing: 1, textTransform: 'uppercase' },
  state: { marginTop: 26, borderRadius: 2, borderWidth: 0, borderTopWidth: 1, borderColor: '#39372F', paddingVertical: 22, alignItems: 'flex-start' },
  stateTitle: { fontSize: 20, lineHeight: 24, fontFamily: 'serif', fontWeight: '400', marginTop: 9, textAlign: 'left' },
  stateText: { fontSize: 12, lineHeight: 18, textAlign: 'left', marginTop: 6, marginBottom: 16 },
  empty: { borderRadius: 2, borderWidth: 0, borderTopWidth: 1, borderColor: '#39372F', borderStyle: 'solid', paddingVertical: 23, paddingHorizontal: 0, alignItems: 'flex-start', marginTop: 12 },
  emptyIcon: { width: 38, height: 38, borderRadius: 0, alignItems: 'center', justifyContent: 'center', marginBottom: 5 },
});
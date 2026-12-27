import React, { useMemo, useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import * as DocumentPicker from 'expo-document-picker';
import { File as ExpoFile } from 'expo-file-system';
import { fetch as expoFetch } from 'expo/fetch';
import { Feather } from '@expo/vector-icons';
import { useLocalSearchParams, useRouter } from 'expo-router';
import {
  getListAnalysisRunFindingsQueryKey,
  useAnalyseProjectFile,
  useApplyConfirmedAnalysisFindings,
  useCreateProjectFile,
  useGetProject,
  useListAnalysisRunFindings,
  useListProjectAnalysisRuns,
  useRequestUploadUrl,
  useUpdateProposedFinding,
} from '@workspace/api-client-react';
import { useColors } from '@/hooks/useColors';
import { ActionButton, EmptyState, ErrorState, IconButton, Screen, SectionHeading, Skeleton, StatusPill, formatDate } from '@/components/FieldUI';
import { uploadPlanAsset } from '@/lib/plan-upload';

export default function ProjectDetailScreen() {
  const colors = useColors();
  const router = useRouter();
  const { id } = useLocalSearchParams<{ id: string }>();
  const project = useGetProject(id);
  const runs = useListProjectAnalysisRuns(id);
  const latestRun = runs.data?.[0];
  const findings = useListAnalysisRunFindings(latestRun?.id ?? '', { query: { enabled: !!latestRun?.id, queryKey: getListAnalysisRunFindingsQueryKey(latestRun?.id ?? '') } });
  const [uploading, setUploading] = useState(false);
  const requestUpload = useRequestUploadUrl();
  const createFile = useCreateProjectFile();
  const analyse = useAnalyseProjectFile();
  const updateFinding = useUpdateProposedFinding();
  const applyFindings = useApplyConfirmedAnalysisFindings();

  if (project.isLoading) return <ProjectLoading />;
  if (project.isError || !project.data) return <Screen><ErrorState message="This project could not be opened." onRetry={() => project.refetch()} /></Screen>;
  const detail = project.data;

  const uploadPlan = async () => {
    // Let Android return every selected file so unsupported files can be rejected
    // here without leaving the project screen. Some file providers ignore MIME
    // filters, and Samsung Browser can otherwise return an empty picker result.
    const result = await DocumentPicker.getDocumentAsync({ type: '*/*', copyToCacheDirectory: true });
    if (result.canceled || !result.assets[0]) return;
    const asset = result.assets[0];
    setUploading(true);
    try {
      const sourceFile = new ExpoFile(asset.uri);
      const sizeBytes = asset.size ?? sourceFile.size ?? 0;
      await uploadPlanAsset({
        asset: { name: asset.name, sizeBytes, mimeType: asset.mimeType },
        sourceFile,
        requestUpload: (data) => requestUpload.mutateAsync({ data }),
        uploadToStorage: ({ uploadURL, contentType, sourceFile: file }) => expoFetch(uploadURL, {
          method: 'PUT',
          headers: { 'Content-Type': contentType },
          body: file,
        }),
        createFile: (data) => createFile.mutateAsync({
          id,
          data: { ...data, category: 'plan', pageCount: null },
        }),
      });
      await project.refetch();
    } catch (error) {
      const message = error instanceof Error ? error.message : 'The plan was not added. Check your connection and try again.';
      Alert.alert('Upload failed', message);
    } finally {
      setUploading(false);
    }
  };

  return (
    <Screen>
      <View style={styles.topbar}><IconButton icon="arrow-left" label="Back to projects" testID="back-projects" onPress={() => router.back()} /><Text style={[styles.topbarLabel, { color: colors.mutedForeground }]}>PROJECT  /  DETAIL</Text><IconButton icon="more-horizontal" label="Project actions" testID="project-actions" onPress={() => Alert.alert('Project actions', 'Project editing is available from the web workspace.')} /></View>
      <View style={styles.hero}><View style={styles.heroMeta}><StatusPill label={detail.status} tone={detail.status === 'active' ? 'orange' : 'neutral'} /><Text style={[styles.updated, { color: colors.mutedForeground }]}>Updated {formatDate(detail.updatedAt)}</Text></View><Text style={[styles.title, { color: colors.foreground }]}>{detail.name}</Text><View style={styles.location}><Feather name="map-pin" size={14} color={colors.primary} /><Text style={[styles.locationText, { color: colors.mutedForeground }]}>{detail.siteAddress || 'Site address not set'}</Text></View></View>
      <View style={[styles.costPanel, { backgroundColor: colors.card, borderColor: colors.border }]}><View><Text style={[styles.panelLabel, { color: colors.mutedForeground }]}>EST. MATERIAL COST</Text><Text style={[styles.cost, { color: colors.foreground }]}>{formatCurrency(detail.estimatedMaterialCost)}</Text></View></View>

      <SectionHeading eyebrow="SOURCE PLANS" title="Plan files" action="Add plan" onAction={uploadPlan} testID="add-plan-link" />
      {detail.files.length === 0 ? <EmptyState icon="file-plus" title="No plans attached" message="Upload a PDF or plan image to begin an auditable takeoff." action={<ActionButton label="Upload a plan" icon="upload" onPress={uploadPlan} testID="upload-plan" loading={uploading} />} /> : <View style={styles.stack}>{detail.files.map((file) => <PlanRow key={file.id} file={file} onPress={() => router.push(`/file/${id}/${file.id}`)} onAnalyse={() => analyse.mutate({ id, fileId: file.id }, { onSuccess: () => { runs.refetch(); }, onError: () => Alert.alert('Analysis failed', 'The plan could not be analysed.') })} analysing={analyse.isPending} />)}</View>}

      <SectionHeading eyebrow="AI REVIEW" title="Findings" action={latestRun ? 'Apply confirmed' : undefined} onAction={latestRun ? () => applyFindings.mutate({ id, runId: latestRun.id }, { onSuccess: () => project.refetch(), onError: () => Alert.alert('Could not apply', 'Review the findings and try again.') }) : undefined} testID="apply-findings" />
      <AnalysisPanel run={latestRun} findings={findings.data ?? []} loading={findings.isLoading} onReview={(findingId, status) => updateFinding.mutate({ findingId, data: { status } }, { onSuccess: () => findings.refetch() })} />

      <SectionHeading eyebrow="TAKEOFF" title="Materials" />
      {detail.takeoffItems.length === 0 ? <EmptyState icon="clipboard" title="Takeoff is still forming" message="Confirmed measurements will become order-ready materials here." /> : <View style={styles.stack}>{detail.takeoffItems.map((item) => <View key={item.id} style={[styles.material, { backgroundColor: colors.card, borderColor: colors.border }]}><View style={{ flex: 1 }}><Text style={[styles.materialTitle, { color: colors.foreground }]}>{item.description}</Text><Text style={[styles.materialSub, { color: colors.mutedForeground }]}>{item.formula} · {item.finalOrderUnit}</Text></View><Text style={[styles.quantity, { color: colors.primary }]}>{trimNumber(item.finalOrderQuantity)}</Text></View>)}</View>}

      <SectionHeading eyebrow="MEASUREMENTS" title={`${detail.measurements.length} verified inputs`} />
      {detail.measurements.length === 0 ? <Text style={[styles.mutedCopy, { color: colors.mutedForeground }]}>No verified measurements yet.</Text> : <View style={styles.measureGrid}>{detail.measurements.slice(0, 6).map((measurement) => <View key={measurement.id} style={[styles.measure, { backgroundColor: colors.card, borderColor: colors.border }]}><Text style={[styles.measureValue, { color: colors.foreground }]}>{trimNumber(measurement.normalizedValue)} <Text style={{ color: colors.primary }}>{measurement.normalizedUnit}</Text></Text><Text numberOfLines={1} style={[styles.measureLabel, { color: colors.mutedForeground }]}>{measurement.label}</Text></View>)}</View>}
    </Screen>
  );
}

function PlanRow({ file, onPress, onAnalyse, analysing }: { file: any; onPress: () => void; onAnalyse: () => void; analysing: boolean }) {
  const colors = useColors();
  return <View style={[styles.planRow, { backgroundColor: colors.card, borderColor: colors.border }]}><View style={[styles.fileIcon, { backgroundColor: colors.muted }]}><Feather name={file.contentType === 'application/pdf' ? 'file-text' : 'image'} size={20} color={colors.primary} /></View><View style={styles.fileInfo}><Text numberOfLines={1} style={[styles.fileName, { color: colors.foreground }]}>{file.fileName}</Text><Text style={[styles.fileMeta, { color: colors.mutedForeground }]}>{file.pageCount ? `${file.pageCount} pages` : 'Plan file'} · {formatBytes(file.sizeBytes)}</Text><View style={styles.fileActions}><ActionButton label="Open" icon="eye" onPress={onPress} testID={`open-file-${file.id}`} secondary /><ActionButton label="Analyse" icon="cpu" onPress={onAnalyse} testID={`analyse-file-${file.id}`} loading={analysing} /></View></View></View>;
}

function AnalysisPanel({ run, findings, loading, onReview }: { run: any; findings: any[]; loading: boolean; onReview: (id: string, status: 'confirmed' | 'rejected') => void }) {
  const colors = useColors();
  if (!run) return <EmptyState icon="cpu" title="No analysis run yet" message="Open a plan above and start analysis when the drawing is ready." />;
  if (run.status === 'processing' || run.status === 'queued') return <View style={[styles.analysisStatus, { backgroundColor: colors.card, borderColor: colors.border }]}><Feather name="loader" size={20} color={colors.primary} /><View><Text style={[styles.fileName, { color: colors.foreground }]}>Reading plan evidence</Text><Text style={[styles.fileMeta, { color: colors.mutedForeground }]}>The analysis is still running. Check back shortly.</Text></View></View>;
  if (run.status === 'failed') return <View style={[styles.analysisStatus, { backgroundColor: colors.card, borderColor: colors.border }]}><Feather name="alert-circle" size={20} color={colors.destructive} /><Text style={[styles.fileName, { color: colors.foreground, flex: 1 }]}>{run.error || 'Analysis failed'}</Text></View>;
  if (loading) return <View style={styles.stack}><Skeleton height={90} /><Skeleton height={90} /></View>;
  if (!findings.length) return <EmptyState icon="check-circle" title="No findings to review" message="No selectable evidence was found in this plan." />;
  return <View style={styles.stack}>{findings.map((finding) => <View key={finding.id} style={[styles.finding, { backgroundColor: colors.card, borderColor: colors.border }]}><View style={styles.findingTop}><StatusPill label={`${Math.round(finding.confidence * 100)}% confidence`} tone={finding.status === 'confirmed' ? 'teal' : finding.status === 'rejected' ? 'red' : 'orange'} /><Text style={[styles.page, { color: colors.mutedForeground }]}>PAGE {finding.pageNumber}</Text></View><Text style={[styles.findingTitle, { color: colors.foreground }]}>{finding.detectedItem}</Text><Text numberOfLines={2} style={[styles.evidence, { color: colors.mutedForeground }]}>&ldquo;{finding.evidence}&rdquo;</Text><View style={styles.findingBottom}><Text style={[styles.findingData, { color: colors.primary }]}>{finding.measurementValue ? `${finding.measurementValue} ${finding.measurementUnit ?? ''}` : finding.pipeSize || finding.category}</Text><View style={styles.reviewActions}><ActionButton label="Reject" onPress={() => onReview(finding.id, 'rejected')} testID={`reject-finding-${finding.id}`} secondary /><ActionButton label="Confirm" onPress={() => onReview(finding.id, 'confirmed')} testID={`confirm-finding-${finding.id}`} /></View></View></View>)}</View>;
}

function ProjectLoading() {
  return <Screen><View style={{ marginTop: 10 }}><Skeleton width={42} height={42} /><View style={{ marginTop: 32 }}><Skeleton width={100} height={11} /><Skeleton width={260} height={31} /><Skeleton width={190} height={16} /><Skeleton height={82} /><Skeleton height={120} /><Skeleton height={120} /></View></View></Screen>;
}

function trimNumber(value: number) { return Number.isInteger(value) ? String(value) : value.toFixed(2).replace(/0+$/, '').replace(/\.$/, ''); }
function formatBytes(bytes: number) { if (!bytes) return 'Size unknown'; if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`; return `${(bytes / 1024 / 1024).toFixed(1)} MB`; }
function formatCurrency(value: number) { return new Intl.NumberFormat('en-AU', { style: 'currency', currency: 'AUD', maximumFractionDigits: 0 }).format(value || 0); }

const styles = StyleSheet.create({
  topbar: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingBottom: 8, borderBottomWidth: 1, borderBottomColor: '#39372F' },
  topbarLabel: { fontSize: 8, fontWeight: '600', letterSpacing: 1.4, fontFamily: 'monospace' },
  hero: { marginTop: 25 },
  heroMeta: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  updated: { fontSize: 9, fontFamily: 'monospace' },
  title: { fontFamily: 'serif', fontSize: 36, lineHeight: 40, fontWeight: '400', letterSpacing: -0.6, marginTop: 12 },
  location: { flexDirection: 'row', gap: 6, alignItems: 'center', marginTop: 7 },
  locationText: { fontSize: 11, flex: 1 },
  costPanel: { marginTop: 19, paddingVertical: 14, paddingHorizontal: 0, borderRadius: 0, borderWidth: 0, borderTopWidth: 1, borderBottomWidth: 1, flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  panelLabel: { fontSize: 8, fontWeight: '600', letterSpacing: 1.5, fontFamily: 'monospace' },
  cost: { fontFamily: 'serif', fontSize: 35, lineHeight: 40, fontWeight: '400', marginTop: 4 },
  costIcon: { width: 0, height: 0 },
  stack: { gap: 0 },
  planRow: { borderRadius: 0, borderWidth: 0, borderBottomWidth: 1, paddingVertical: 13, paddingHorizontal: 0, flexDirection: 'row', gap: 12 },
  fileIcon: { width: 34, height: 38, borderRadius: 0, alignItems: 'center', justifyContent: 'center' },
  fileInfo: { flex: 1 },
  fileName: { fontSize: 13, fontWeight: '600' },
  fileMeta: { fontSize: 9, marginTop: 4, fontFamily: 'monospace' },
  fileActions: { flexDirection: 'row', gap: 7, marginTop: 9 },
  analysisStatus: { borderRadius: 0, borderWidth: 0, borderTopWidth: 1, borderBottomWidth: 1, paddingVertical: 14, paddingHorizontal: 0, flexDirection: 'row', alignItems: 'center', gap: 12 },
  finding: { borderRadius: 0, borderWidth: 0, borderTopWidth: 1, borderBottomWidth: 1, paddingVertical: 13, paddingHorizontal: 0 },
  findingTop: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  page: { fontSize: 8, fontWeight: '600', letterSpacing: 1, fontFamily: 'monospace' },
  findingTitle: { fontSize: 16, fontFamily: 'serif', fontWeight: '400', marginTop: 11 },
  evidence: { fontSize: 10, lineHeight: 16, marginTop: 5 },
  findingBottom: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', marginTop: 11, gap: 7 },
  findingData: { fontSize: 10, fontWeight: '600', flex: 1, fontFamily: 'monospace' },
  reviewActions: { flexDirection: 'row', gap: 6 },
  material: { borderRadius: 0, borderWidth: 0, borderBottomWidth: 1, paddingVertical: 12, paddingHorizontal: 0, flexDirection: 'row', alignItems: 'center', gap: 10 },
  materialTitle: { fontSize: 13, fontWeight: '500' },
  materialSub: { fontSize: 9, marginTop: 4, fontFamily: 'monospace' },
  quantity: { fontSize: 16, fontFamily: 'monospace', fontWeight: '500' },
  mutedCopy: { fontSize: 11, marginTop: 2 },
  measureGrid: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  measure: { width: '48%', borderRadius: 0, borderWidth: 0, borderTopWidth: 1, paddingVertical: 10, paddingHorizontal: 2 },
  measureValue: { fontFamily: 'serif', fontSize: 19, fontWeight: '400' },
  measureLabel: { fontSize: 9, marginTop: 4 },
});
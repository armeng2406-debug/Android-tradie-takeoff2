import React, { useEffect, useMemo, useState } from 'react';
import { ActivityIndicator, Alert, Image, Pressable, StyleSheet, Text, View } from 'react-native';
import { WebView } from 'react-native-webview';
import type { WebViewMessageEvent } from 'react-native-webview';
import { Feather } from '@expo/vector-icons';
import { Asset } from 'expo-asset';
import { File as ExpoFile, Paths } from 'expo-file-system';
import * as Sharing from 'expo-sharing';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { getGetStorageObjectQueryKey, useGetProject, useGetStorageObject } from '@workspace/api-client-react';
import { useColors } from '@/hooks/useColors';
import { formatDate, IconButton, PageNavigation, Screen, StatusPill } from '@/components/FieldUI';
import { PlanMarkupTools } from '@/components/PlanMarkupTools';

const PDF_JS_ASSET = require('../../../assets/pdfjs-generated/pdf.min.pdfjs');
const PDF_WORKER_ASSET = require('../../../assets/pdfjs-generated/pdf.worker.min.pdfjs');
const RENDERER_FAILURE_FIXTURE = process.env.EXPO_PUBLIC_PLAN_VIEWER_TEST === 'renderer-failure';

function pdfModuleUri(asset: Asset | undefined, name: string) {
  if (!asset?.localUri || !asset.hash) throw new Error('The offline PDF renderer is not available');
  // Metro uses .pdfjs only for packaging. Restore .mjs for WebView module loading.
  const moduleFile = new ExpoFile(Paths.cache, `tradie-pdfjs-${asset.hash}-${name}.mjs`);
  if (!moduleFile.exists) new ExpoFile(asset.localUri).copy(moduleFile);
  return moduleFile.uri;
}

export default function PlanViewerScreen() {
  const colors = useColors();
  const router = useRouter();
  const { projectId, fileId } = useLocalSearchParams<{ projectId: string; fileId: string }>();
  const project = useGetProject(projectId);
  const file = project.data?.files.find((entry) => entry.id === fileId);
  const object = useGetStorageObject(file?.objectPath ?? '', { query: { enabled: !!file?.objectPath, queryKey: getGetStorageObjectQueryKey(file?.objectPath ?? '') } });
  const [assetUri, setAssetUri] = useState<string | null>(null);
  const [pdfError, setPdfError] = useState<string | null>(null);
  const [pdfReady, setPdfReady] = useState(false);
  const [zoom, setZoom] = useState(1);
  const [sharing, setSharing] = useState(false);
  const [shareMessage, setShareMessage] = useState<{ tone: 'success' | 'error'; text: string } | null>(null);
  const [pageNumber, setPageNumber] = useState(1);

  useEffect(() => {
    if (!object.data) return;
    const reader = new FileReader();
    reader.onload = () => setAssetUri(typeof reader.result === 'string' ? reader.result : null);
    reader.readAsDataURL(object.data);
  }, [object.data]);

  const sharePlan = async () => {
    if (sharing) return;
    setShareMessage(null);

    if (!object.data) {
      const message = object.isError
        ? 'The protected plan could not be loaded. Check your connection and try again.'
        : 'Wait for the protected plan to finish loading, then try again.';
      setShareMessage({ tone: 'error', text: message });
      Alert.alert(object.isError ? 'Plan unavailable' : 'Plan is loading', message);
      return;
    }

    setSharing(true);
    try {
      if (!(await Sharing.isAvailableAsync())) {
        throw new Error('Sharing is not available on this device.');
      }

      const safeFileName = file?.fileName.replace(/[^a-zA-Z0-9._-]/g, '_') || 'plan';
      const localFile = new ExpoFile(Paths.cache, `tradie-takeoff-${Date.now()}-${safeFileName}`);
      localFile.create({ overwrite: true });
      localFile.write(new Uint8Array(await object.data.arrayBuffer()));
      await Sharing.shareAsync(localFile.uri, {
        dialogTitle: `Save ${file?.fileName ?? 'plan'}`,
        mimeType: file?.contentType ?? 'application/octet-stream',
      });
      setShareMessage({ tone: 'success', text: 'Plan opened in the device share menu.' });
    } catch (error) {
      const message = error instanceof Error ? error.message : 'The plan could not be saved. Try again.';
      setShareMessage({ tone: 'error', text: message });
      Alert.alert('Could not save plan', message);
    } finally {
      setSharing(false);
    }
  };

  if (!file) return <Screen><View style={styles.missing}><Feather name="file" size={25} color={colors.primary} /><Text style={[styles.title, { color: colors.foreground }]}>Plan file unavailable</Text><Text style={[styles.copy, { color: colors.mutedForeground }]}>This file may have been removed from the project.</Text><IconButton icon="arrow-left" label="Go back" testID="viewer-back" onPress={() => router.back()} /></View></Screen>;

  const isImage = file.contentType.startsWith('image/');
  const totalPages = isImage ? 1 : Math.max(1, file.pageCount ?? 1);
  const resetPdfRenderState = () => {
    if (!isImage) {
      setPdfReady(false);
      setPdfError(null);
    }
  };
  const moveToPage = (nextPage: number) => {
    const boundedPage = Math.min(totalPages, Math.max(1, nextPage));
    if (boundedPage === pageNumber) return;
    resetPdfRenderState();
    setPageNumber(boundedPage);
  };
  const adjustZoom = (change: (value: number) => number) => {
    resetPdfRenderState();
    setZoom(change);
  };
  return (
    <Screen scroll={false}>
      <View style={styles.screenLayout}>
      <View style={styles.topbar}><IconButton icon="arrow-left" label="Back to project" testID="viewer-back" onPress={() => router.back()} /><View style={styles.topTitle}><Text numberOfLines={1} style={[styles.topLabel, { color: colors.foreground }]}>{file.fileName}</Text><Text style={[styles.topMeta, { color: colors.mutedForeground }]}>PLAN VIEWER</Text></View>{sharing ? <View style={[styles.shareLoading, { backgroundColor: colors.card, borderColor: colors.border }]}><ActivityIndicator size="small" color={colors.primary} /><Text style={[styles.shareLoadingText, { color: colors.mutedForeground }]}>Preparing</Text></View> : <IconButton icon="download" label="Save or share plan" testID="download-plan" onPress={sharePlan} />}</View>
      {shareMessage ? <View style={[styles.shareMessage, { backgroundColor: shareMessage.tone === 'error' ? colors.secondary : colors.primaryWash }]}><Feather name={shareMessage.tone === 'error' ? 'alert-circle' : 'check-circle'} size={15} color={shareMessage.tone === 'error' ? colors.destructive : colors.primary} /><Text style={[styles.shareMessageText, { color: colors.foreground }]}>{shareMessage.text}</Text></View> : null}
      <View style={styles.toolbar}><StatusPill label={file.contentType === 'application/pdf' ? 'PDF' : 'IMAGE'} tone="orange" /><Text style={[styles.toolbarMeta, { color: colors.mutedForeground }]}>{file.pageCount ? `${file.pageCount} pages` : 'Single plan'} · {formatDate(file.uploadDate)}</Text><View style={styles.zoomControls}><IconButton icon="minus" label="Zoom out" testID="zoom-out" onPress={() => adjustZoom((value) => Math.max(0.7, value - 0.1))} /><Text style={[styles.zoomLabel, { color: colors.foreground }]}>{Math.round(zoom * 100)}%</Text><IconButton icon="plus" label="Zoom in" testID="zoom-in" onPress={() => adjustZoom((value) => Math.min(1.7, value + 0.1))} /><Pressable testID="fit-sheet" accessibilityRole="button" accessibilityLabel="Fit sheet" onPress={() => adjustZoom(() => 1)} style={styles.fitButton}><Feather name="maximize" size={13} color={colors.foreground} /><Text style={[styles.fitText, { color: colors.foreground }]}>Fit</Text></Pressable></View></View>
      {!isImage && totalPages > 1 ? <PageNavigation pageNumber={pageNumber} totalPages={totalPages} onPrevious={() => moveToPage(pageNumber - 1)} onNext={() => moveToPage(pageNumber + 1)} /> : null}
      <View style={[styles.viewer, { backgroundColor: colors.card, borderColor: colors.border }]}>
          {assetUri && isImage ? <Image source={{ uri: assetUri }} resizeMode="contain" style={[styles.image, { transform: [{ scale: zoom }] }]} /> : assetUri && !isImage ? <ProtectedPdfView assetUri={assetUri} pageNumber={pageNumber} zoom={zoom} ready={pdfReady} onMessage={(event) => {
           const message = parsePdfViewerMessage(event);
            if (message?.type === 'ready') {
              setPdfError(null);
              setPdfReady(true);
            }
            if (message?.type === 'error') {
              setPdfReady(false);
              setPdfError(message.message ?? 'PDF renderer error');
            }
          }} onError={(message) => {
            setPdfReady(false);
            setPdfError(message);
          }} /> : <PlanLoading colors={colors} loading={object.isLoading} />}
          {pdfError ? <View testID="protected-pdf-error" style={[styles.pdfError, { backgroundColor: colors.card }]}><Feather name="alert-circle" size={18} color={colors.destructive} /><Text style={[styles.pdfErrorText, { color: colors.foreground }]}>{pdfError}</Text></View> : null}
        <View style={[styles.pageBadge, { backgroundColor: colors.foreground }]}><Text style={[styles.pageBadgeText, { color: colors.background }]}>{String(pageNumber).padStart(2, '0')}</Text></View>
        <PlanMarkupTools
          projectId={projectId}
          fileId={fileId}
          pageNumber={pageNumber}
          calibration={file.calibrations.find((candidate) => candidate.pageNumber === pageNumber)}
          onChanged={() => project.refetch()}
        />
      </View>
      <View style={[styles.infoCard, { backgroundColor: colors.card, borderColor: colors.border }]}><View style={[styles.infoIcon, { backgroundColor: colors.primaryWash }]}><Feather name="info" size={16} color={colors.primary} /></View><View style={{ flex: 1 }}><Text style={[styles.infoTitle, { color: colors.foreground }]}>Evidence stays traceable</Text><Text style={[styles.infoCopy, { color: colors.mutedForeground }]}>Measurements and findings from this drawing keep their page reference when they move into the takeoff.</Text></View></View>
      </View>
    </Screen>
  );
}

function ProtectedPdfView({
  assetUri,
  pageNumber,
  zoom,
  ready,
  onMessage,
  onError,
}: {
  assetUri: string;
  pageNumber: number;
  zoom: number;
  ready: boolean;
  onMessage: (event: WebViewMessageEvent) => void;
  onError: (message: string) => void;
}) {
  const [rendererUris, setRendererUris] = useState<{ pdfJsUri: string; pdfWorkerUri: string } | null>(null);
  const source = useMemo(
    () => (rendererUris ? { html: buildPdfViewerHtml(assetUri, pageNumber, zoom, rendererUris), baseUrl: 'file:///' } : null),
    [assetUri, pageNumber, rendererUris, zoom],
  );

  useEffect(() => {
    let active = true;
    if (RENDERER_FAILURE_FIXTURE) {
      onError('The offline PDF renderer fixture failed to load');
      return () => {
        active = false;
      };
    }
    Promise.all([Asset.loadAsync(PDF_JS_ASSET), Asset.loadAsync(PDF_WORKER_ASSET)])
      .then(([pdfJsAssets, workerAssets]) => {
        const pdfJsUri = pdfModuleUri(pdfJsAssets[0], 'renderer');
        const pdfWorkerUri = pdfModuleUri(workerAssets[0], 'worker');
        if (active) setRendererUris({ pdfJsUri, pdfWorkerUri });
      })
      .catch((error: unknown) => {
        if (!active) return;
        onError(error instanceof Error ? error.message : 'The offline PDF renderer is not available');
      });
    return () => {
      active = false;
    };
  }, []);

  if (!source) {
    return <View testID="protected-pdf-renderer-loading" style={styles.webviewLoading}><ActivityIndicator /></View>;
  }

  return (
    <WebView
      key={`protected-pdf-page-${pageNumber}-${Math.round(zoom * 100)}`}
      originWhitelist={['*']}
      javaScriptEnabled
      domStorageEnabled
      source={source}
      onMessage={onMessage}
      onError={() => onError('The protected PDF viewer could not load on this device')}
      testID={ready ? 'protected-pdf-rendered' : 'protected-pdf-rendering'}
      allowFileAccess
      allowFileAccessFromFileURLs
      allowUniversalAccessFromFileURLs
      allowingReadAccessToURL="file:///"
      style={styles.webview}
      accessibilityLabel="Protected PDF plan page"
    />
  );
}

function parsePdfViewerMessage(event: WebViewMessageEvent): { type: 'ready' | 'error'; message?: string } | null {
  try {
    const value = JSON.parse(event.nativeEvent.data);
    if (value?.type === 'ready' || value?.type === 'error') return value;
  } catch {
    // Ignore non-protocol WebView messages.
  }
  return null;
}

function buildPdfViewerHtml(
  assetUri: string,
  pageNumber: number,
  zoom: number,
  rendererUris: { pdfJsUri: string; pdfWorkerUri: string },
) {
  const base64 = assetUri.slice(assetUri.indexOf(',') + 1);
  const safePageNumber = Math.max(1, Math.floor(pageNumber));
  const safeZoom = Math.max(0.7, Math.min(1.7, zoom));
  return `<!doctype html>
<html>
  <head>
    <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
    <style>
      html, body { margin: 0; padding: 0; background: transparent; overflow: auto; }
      #page { display: block; margin: 0 auto; max-width: 100%; height: auto; transform-origin: top center; }
      #status { color: #858585; font: 14px sans-serif; padding: 24px; text-align: center; }
    </style>
  </head>
  <body>
    <div id="status">Loading protected plan…</div>
    <canvas id="page"></canvas>
    <script type="module">
      window.pdfjsReady = import(${JSON.stringify(rendererUris.pdfJsUri)}).then(function (module) {
        window.pdfjsLib = module;
        return module;
      });
    </script>
    <script>
      (async function () {
        const status = document.getElementById('status');
        const canvas = document.getElementById('page');
        try {
          await Promise.race([
            window.pdfjsReady,
            new Promise((_, reject) => window.setTimeout(() => reject(new Error('PDF renderer did not load')), 10000)),
          ]);
          if (!window.pdfjsLib) throw new Error('PDF renderer did not load');
          window.pdfjsLib.GlobalWorkerOptions.workerSrc =
            ${JSON.stringify(rendererUris.pdfWorkerUri)};
          const raw = atob(${JSON.stringify(base64)});
          const bytes = new Uint8Array(raw.length);
          for (let index = 0; index < raw.length; index += 1) bytes[index] = raw.charCodeAt(index);
          let documentProxy;
          try {
            documentProxy = await window.pdfjsLib.getDocument({ data: bytes, useWorkerFetch: false }).promise;
          } catch (workerError) {
            documentProxy = await window.pdfjsLib.getDocument({
              data: bytes,
              useWorkerFetch: false,
              disableWorker: true,
            }).promise;
          }
           const page = await documentProxy.getPage(${safePageNumber});
          const availableWidth = Math.max(240, document.documentElement.clientWidth - 8);
          const baseViewport = page.getViewport({ scale: 1 });
          const scale = availableWidth / baseViewport.width * ${safeZoom};
          const viewport = page.getViewport({ scale: scale });
          const ratio = window.devicePixelRatio || 1;
          canvas.width = Math.ceil(viewport.width * ratio);
          canvas.height = Math.ceil(viewport.height * ratio);
          canvas.style.width = viewport.width + 'px';
          canvas.style.height = viewport.height + 'px';
          await page.render({
            canvasContext: canvas.getContext('2d'),
            viewport: viewport,
            transform: ratio !== 1 ? [ratio, 0, 0, ratio, 0, 0] : null,
          }).promise;
          status.remove();
          window.ReactNativeWebView.postMessage(JSON.stringify({ type: 'ready' }));
        } catch (error) {
          status.textContent = 'This protected PDF could not be rendered on this device.';
          window.ReactNativeWebView.postMessage(JSON.stringify({
            type: 'error',
            message: error && error.message ? error.message : 'PDF renderer error',
          }));
        }
      })();
    </script>
  </body>
</html>`;
}

function PlanLoading({ colors, loading }: { colors: ReturnType<typeof useColors>; loading: boolean }) {
  return <View testID="protected-pdf-file-loading" style={styles.placeholder}><View style={[styles.grid, { borderColor: colors.border }]} /><View style={[styles.placeholderMark, { backgroundColor: colors.muted }]}><Feather name={loading ? 'loader' : 'file-text'} size={28} color={colors.primary} /></View><Text style={[styles.placeholderTitle, { color: colors.foreground }]}>{loading ? 'Loading plan file' : 'Preview unavailable'}</Text><Text style={[styles.placeholderCopy, { color: colors.mutedForeground }]}>{loading ? 'Fetching the protected drawing…' : 'Open this file on the web workspace to view the original.'}</Text><ActivityIndicator color={colors.primary} /></View>;
}

const styles = StyleSheet.create({
  screenLayout: { flex: 1, gap: 7, paddingTop: 4 },
  topbar: { flexDirection: 'row', alignItems: 'center', gap: 8, paddingBottom: 6, borderBottomWidth: 1, borderBottomColor: '#39372F' },
  topTitle: { flex: 1, alignItems: 'flex-start', paddingLeft: 3 },
  topLabel: { fontFamily: 'serif', fontSize: 17, lineHeight: 20, fontWeight: '400', maxWidth: 180 },
  topMeta: { fontSize: 7, fontWeight: '600', letterSpacing: 1.4, marginTop: 2, fontFamily: 'monospace' },
  shareLoading: { height: 40, minWidth: 67, borderRadius: 2, borderWidth: 1, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 6, paddingHorizontal: 7 },
  shareLoadingText: { fontSize: 8, fontWeight: '600' },
  shareMessage: { marginTop: 4, borderRadius: 2, paddingHorizontal: 9, paddingVertical: 7, flexDirection: 'row', alignItems: 'center', gap: 7 },
  shareMessageText: { flex: 1, fontSize: 9, lineHeight: 13 },
  toolbar: { flexDirection: 'row', alignItems: 'center', gap: 6, marginTop: 5, marginBottom: 0, minHeight: 42 },
  toolbarMeta: { fontSize: 8, flex: 1, fontFamily: 'monospace' },
  zoomControls: { flexDirection: 'row', alignItems: 'center', gap: 3 },
  zoomLabel: { fontSize: 9, width: 32, textAlign: 'center', fontFamily: 'monospace' },
  fitButton: { minHeight: 38, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 4, paddingHorizontal: 7, borderWidth: 1, borderColor: '#39372F' },
  fitText: { fontSize: 8, fontWeight: '500' },
  viewer: { flex: 1, minHeight: 180, marginTop: 1, marginBottom: 0, borderRadius: 0, borderWidth: 1, overflow: 'hidden', alignItems: 'center', justifyContent: 'center' },
  image: { width: '100%', height: '100%' },
  webview: { width: '100%', height: '100%', backgroundColor: 'transparent' },
  webviewLoading: { width: '100%', height: '100%', alignItems: 'center', justifyContent: 'center' },
  pdfError: { ...StyleSheet.absoluteFill, alignItems: 'center', justifyContent: 'center', padding: 24 },
  pdfErrorText: { fontSize: 11, lineHeight: 16, marginTop: 8, textAlign: 'center' },
  placeholder: { width: '100%', height: '100%', alignItems: 'center', justifyContent: 'center', padding: 25 },
  grid: { ...StyleSheet.absoluteFill, opacity: 0.2, borderWidth: 1, backgroundColor: 'transparent' },
  placeholderMark: { width: 52, height: 52, borderRadius: 0, alignItems: 'center', justifyContent: 'center' },
  placeholderTitle: { fontFamily: 'serif', fontSize: 17, fontWeight: '400', marginTop: 11 },
  placeholderCopy: { textAlign: 'center', fontSize: 10, lineHeight: 15, marginTop: 5, marginBottom: 9, maxWidth: 250 },
  pageBadge: { position: 'absolute', top: 9, right: 9, width: 30, height: 24, borderRadius: 0, alignItems: 'center', justifyContent: 'center' },
  pageBadgeText: { fontSize: 9, fontWeight: '600', fontFamily: 'monospace' },
  infoCard: { marginTop: 0, borderRadius: 0, borderWidth: 0, borderTopWidth: 1, paddingVertical: 8, paddingHorizontal: 0, flexDirection: 'row', gap: 8 },
  infoIcon: { width: 23, height: 23, borderRadius: 0, alignItems: 'center', justifyContent: 'center' },
  infoTitle: { fontSize: 10, fontWeight: '600' },
  infoCopy: { fontSize: 8, lineHeight: 12, marginTop: 2 },
  missing: { alignItems: 'center', justifyContent: 'center', flex: 1, padding: 30 },
  title: { fontFamily: 'serif', fontSize: 24, fontWeight: '400', marginTop: 12 },
  copy: { fontSize: 11, textAlign: 'center', marginTop: 6, marginBottom: 18 },
});
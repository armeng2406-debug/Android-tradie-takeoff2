import React, { useState } from 'react';
import { Linking, Pressable, StyleSheet, Text, View } from 'react-native';
import * as Haptics from 'expo-haptics';
import { Feather } from '@expo/vector-icons';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Redirect } from 'expo-router';
import { makeRedirectUri, ResponseType, useAuthRequest, useAutoDiscovery } from 'expo-auth-session';
import { API_ORIGIN } from '@/lib/api-config';
import { useAuth } from '@/lib/auth';
import { ActionButton, LogoMark } from '@/components/FieldUI';
import { useColors } from '@/hooks/useColors';

export default function LoginScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { token, signInWithToken } = useAuth();
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const discovery = useAutoDiscovery('https://replit.com/oidc');
  const redirectUri = makeRedirectUri({ scheme: 'tradie-takeoff-mobile', path: 'auth/callback' });
  const [request, response, promptAsync] = useAuthRequest(
    {
      clientId: process.env.EXPO_PUBLIC_REPL_ID ?? '',
      redirectUri,
      responseType: ResponseType.Code,
      scopes: ['openid', 'email', 'profile', 'offline_access'],
      usePKCE: true,
      extraParams: { prompt: 'login consent' },
    },
    discovery,
  );

  const startLogin = async () => {
    setBusy(true);
    setMessage('');
    await Haptics.selectionAsync();
    try {
      if (!request || !discovery) {
        setMessage('Secure sign-in is still preparing. Try again in a moment.');
        return;
      }
      await promptAsync();
    } catch {
      setMessage('Sign-in could not open. Check your connection and try again.');
    } finally {
      setBusy(false);
    }
  };

  React.useEffect(() => {
    if (token || !response || response.type !== 'success' || !request?.codeVerifier) return;
    const exchange = async () => {
      setBusy(true);
      setMessage('');
      try {
        const result = await fetch(`${API_ORIGIN}/api/mobile-auth/token-exchange`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
          body: JSON.stringify({
            code: response.params.code,
            code_verifier: request.codeVerifier,
            redirect_uri: redirectUri,
            state: response.params.state ?? request.state,
          }),
        });
        if (!result.ok) throw new Error(`Token exchange failed (${result.status})`);
        const payload = (await result.json()) as { token?: string };
        if (!payload.token) throw new Error('Token exchange returned no session');
        await signInWithToken(payload.token);
      } catch {
        setMessage('Sign-in could not be completed. Please try again.');
      } finally {
        setBusy(false);
      }
    };
    void exchange();
  }, [API_ORIGIN, redirectUri, request, response, signInWithToken, token]);

  if (token) {
    return <Redirect href="/" />;
  }

  return (
    <View style={[styles.screen, { backgroundColor: colors.background, paddingTop: insets.top + 18, paddingBottom: insets.bottom + 20 }]}>
      <View style={styles.top}>
        <LogoMark />
        <View style={[styles.secure, { borderColor: colors.border }]}>
          <Feather name="shield" size={13} color={colors.accentForeground} />
          <Text style={[styles.secureText, { color: colors.accentForeground }]}>SECURE ACCESS</Text>
        </View>
      </View>
      <View style={styles.hero}>
        <View style={[styles.mark, { borderColor: colors.border }]}><Text style={[styles.markGlyph, { color: colors.primary }]}>T</Text></View>
        <Text style={[styles.kicker, { color: colors.primary }]}>FIELD OPERATIONS / 01</Text>
        <Text style={[styles.title, { color: colors.foreground }]}>From plans</Text>
        <Text style={[styles.titleAccent, { color: colors.primary }]}>to price.</Text>
        <Text style={[styles.copy, { color: colors.mutedForeground }]}>Count fixtures, measure pipe runs and price materials from your plans.</Text>
      </View>
      <View style={styles.footer}>
        {message ? <View style={[styles.message, { backgroundColor: colors.muted }]}><Feather name="info" size={16} color={colors.primary} /><Text style={[styles.messageText, { color: colors.foreground }]}>{message}</Text></View> : null}
        <ActionButton label="Continue with secure sign-in" icon="arrow-up-right" onPress={startLogin} testID="login-submit" loading={busy} />
        <View style={styles.reassurance}><Feather name="lock" size={13} color={colors.mutedForeground} /><Text style={[styles.reassuranceText, { color: colors.mutedForeground }]}>Your session is encrypted and stored on this device.</Text></View>
        <Pressable testID="login-help" onPress={() => Linking.openURL('mailto:support@tradietakeoff.app')}><Text style={[styles.help, { color: colors.mutedForeground }]}>Need access? Contact your project admin.</Text></Pressable>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, paddingHorizontal: 22, justifyContent: 'space-between' },
  top: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  secure: { borderRadius: 2, borderWidth: 1, flexDirection: 'row', alignItems: 'center', gap: 6, paddingHorizontal: 9, paddingVertical: 6 },
  secureText: { fontSize: 7, fontWeight: '600', letterSpacing: 1.2, fontFamily: 'monospace' },
  hero: { marginTop: 25 },
  mark: { width: 62, height: 68, borderRadius: 2, borderWidth: 1, alignItems: 'center', justifyContent: 'center', marginBottom: 26 },
  markGlyph: { fontFamily: 'serif', fontSize: 43, fontWeight: '400' },
  kicker: { fontSize: 8, fontWeight: '600', letterSpacing: 1.6, marginBottom: 10, fontFamily: 'monospace' },
  title: { fontFamily: 'serif', fontSize: 54, lineHeight: 50, fontWeight: '400', letterSpacing: -1.2 },
  titleAccent: { fontFamily: 'serif', fontSize: 54, lineHeight: 51, fontWeight: '400', fontStyle: 'italic', letterSpacing: -1.2 },
  copy: { fontSize: 13, lineHeight: 20, maxWidth: 330, marginTop: 15 },
  footer: { gap: 13 },
  message: { borderRadius: 2, padding: 11, flexDirection: 'row', gap: 9, alignItems: 'flex-start' },
  messageText: { flex: 1, fontSize: 11, lineHeight: 16 },
  reassurance: { flexDirection: 'row', justifyContent: 'center', alignItems: 'center', gap: 7 },
  reassuranceText: { fontSize: 9 },
  help: { fontSize: 10, textAlign: 'center', textDecorationLine: 'underline' },
});
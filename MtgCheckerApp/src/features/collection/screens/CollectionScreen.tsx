import { useUiText } from '@/lib/useUiText';
import { getApiErrorMessage } from '@/lib/apiError';
import React, { useCallback, useState } from 'react';
import { ActivityIndicator, FlatList, Modal, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import { Feather } from '@expo/vector-icons';
import { useFocusEffect, useRouter } from 'expo-router';

import { ScreenHeader } from '@/components/ScreenHeader';
import { useToast } from '@/components/Toast';
import { ConfirmModal, EmptyState } from '@/components/ui';
import { SignInPrompt } from '@/features/auth/SignInPrompt';
import { useAuth } from '@/features/auth/AuthProvider';
import { createCollection, deleteCollection, listCollections } from '@/features/collection/api/collectionApi';
import type { Collection } from '@/features/collection/types/collection';
import { useAppTheme } from '@/lib/ThemeProvider';
import { borderRadius, spacing } from '@/lib/theme';

export function CollectionScreen() {
  const ui = useUiText();
  const { theme } = useAppTheme();
  const { account } = useAuth();
  const toast = useToast();
  const router = useRouter();
  const [collections, setCollections] = useState<Collection[]>([]);
  const [loading, setLoading] = useState(true);
  const [createVisible, setCreateVisible] = useState(false);
  const [newName, setNewName] = useState('');
  const [collectionToDelete, setCollectionToDelete] = useState<Collection | null>(null);
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    if (!account) {
      setCollections([]);
      setLoading(false);
      return;
    }
    setLoading(true);
    try {
      setCollections(await listCollections());
    } catch (error) {
      toast.error(ui(getApiErrorMessage(error)));
    } finally {
      setLoading(false);
    }
  }, [account, toast, ui]);

  useFocusEffect(useCallback(() => { void load(); }, [load]));

  const handleCreate = async () => {
    if (!newName.trim() || saving) return;
    setSaving(true);
    try {
      const created = await createCollection(newName.trim());
      setCollections((current) => [...current, created].sort((a, b) => a.name.localeCompare(b.name)));
      setNewName('');
      setCreateVisible(false);
      toast.success(ui('Collection created.'));
    } catch (error) {
      toast.error(ui(getApiErrorMessage(error)));
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!collectionToDelete || saving) return;
    setSaving(true);
    try {
      await deleteCollection(collectionToDelete.id);
      setCollections((current) => current.filter((item) => item.id !== collectionToDelete.id));
      toast.success(ui('Collection deleted.'));
    } catch (error) {
      toast.error(ui(getApiErrorMessage(error)));
    } finally {
      setSaving(false);
      setCollectionToDelete(null);
    }
  };

  if (!account) {
    return (
      <View style={[styles.root, { backgroundColor: theme.background }]}>
        <ScreenHeader title={ui('Collection')} />
        <SignInPrompt purpose="collection" />
      </View>
    );
  }

  return (
    <View style={[styles.root, { backgroundColor: theme.background }]}>
      <ScreenHeader
        title={ui('Collection')}
        rightAction={(
          <Pressable onPress={() => setCreateVisible(true)} style={[styles.addButton, { backgroundColor: theme.accent }]}>
            <Feather name="plus" size={17} color={theme.accentContrast} />
            <Text style={[styles.addButtonText, { color: theme.accentContrast }]}>{ui('New Collection')}</Text>
          </Pressable>
        )}
      />

      {loading ? <ActivityIndicator color={theme.accent} style={styles.loading} /> : (
        <FlatList
          data={collections}
          keyExtractor={(item) => item.id}
          contentContainerStyle={[styles.list, collections.length === 0 && styles.emptyList]}
          refreshing={loading}
          onRefresh={() => void load()}
          ListEmptyComponent={(
            <EmptyState
              icon="archive"
              title={ui('No collections yet')}
              message={ui('Create a collection to organize your card printings.')}
            />
          )}
          renderItem={({ item }) => (
            <Pressable
              onPress={() => router.push({ pathname: '/collection/[collectionId]', params: { collectionId: item.id } })}
              style={({ pressed }) => [styles.collectionCard, { backgroundColor: theme.surface, borderColor: theme.border, opacity: pressed ? 0.84 : 1 }]}
            >
              <View style={[styles.collectionIcon, { backgroundColor: `${theme.accent}20` }]}>
                <Feather name="layers" size={22} color={theme.accent} />
              </View>
              <View style={styles.collectionInfo}>
                <Text style={[styles.collectionName, { color: theme.text }]} numberOfLines={1}>{item.name}</Text>
                <Text style={[styles.collectionHint, { color: theme.textSecondary }]}>{ui('Open collection')}</Text>
              </View>
              <Pressable
                accessibilityRole="button"
                accessibilityLabel={ui('Delete collection')}
                hitSlop={8}
                onPress={(event) => { event.stopPropagation(); setCollectionToDelete(item); }}
                style={styles.deleteButton}
              >
                <Feather name="trash-2" size={17} color={theme.danger} />
              </Pressable>
              <Feather name="chevron-right" size={19} color={theme.textSecondary} />
            </Pressable>
          )}
        />
      )}

      <Modal visible={createVisible} transparent animationType="fade" onRequestClose={() => setCreateVisible(false)}>
        <View style={styles.backdrop}>
          <View style={[styles.dialog, { backgroundColor: theme.surface, borderColor: theme.border }]}>
            <Text style={[styles.dialogTitle, { color: theme.text }]}>{ui('New Collection')}</Text>
            <TextInput
              autoFocus
              maxLength={100}
              value={newName}
              onChangeText={setNewName}
              placeholder={ui('Collection name')}
              placeholderTextColor={theme.textSecondary}
              onSubmitEditing={() => void handleCreate()}
              style={[styles.nameInput, { color: theme.text, borderColor: theme.border }]}
            />
            <View style={styles.dialogActions}>
              <Pressable onPress={() => setCreateVisible(false)} style={styles.dialogAction}>
                <Text style={{ color: theme.textSecondary }}>{ui('Cancel')}</Text>
              </Pressable>
              <Pressable disabled={!newName.trim() || saving} onPress={() => void handleCreate()} style={[styles.dialogAction, { backgroundColor: theme.accent, opacity: !newName.trim() || saving ? 0.5 : 1 }]}>
                {saving ? <ActivityIndicator size="small" color={theme.accentContrast} /> : <Text style={{ color: theme.accentContrast, fontWeight: '700' }}>{ui('Create')}</Text>}
              </Pressable>
            </View>
          </View>
        </View>
      </Modal>

      <ConfirmModal
        visible={!!collectionToDelete}
        title={ui('Delete collection?')}
        message={ui('Deleting this collection will permanently remove all cards inside it.')}
        confirmLabel={ui('Delete collection')}
        cancelLabel={ui('Cancel')}
        icon="trash-2"
        isDestructive
        onConfirm={() => void handleDelete()}
        onCancel={() => setCollectionToDelete(null)}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  addButton: { minHeight: 38, paddingHorizontal: spacing.md, borderRadius: borderRadius.full, alignItems: 'center', justifyContent: 'center', flexDirection: 'row', gap: 5 },
  addButtonText: { fontSize: 12, fontWeight: '800' },
  loading: { marginTop: spacing.xxxl },
  list: { paddingHorizontal: spacing.md, paddingBottom: spacing.huge, gap: spacing.sm },
  emptyList: { flexGrow: 1, justifyContent: 'center' },
  collectionCard: { minHeight: 82, borderWidth: 1, borderRadius: borderRadius.lg, padding: spacing.md, flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  collectionIcon: { width: 46, height: 46, borderRadius: borderRadius.md, alignItems: 'center', justifyContent: 'center' },
  collectionInfo: { flex: 1, gap: 5 },
  collectionName: { fontSize: 16, fontWeight: '800' },
  collectionHint: { fontSize: 12 },
  deleteButton: { minWidth: 36, minHeight: 40, alignItems: 'center', justifyContent: 'center' },
  backdrop: { flex: 1, justifyContent: 'center', padding: spacing.lg, backgroundColor: 'rgba(0,0,0,0.68)' },
  dialog: { padding: spacing.lg, borderWidth: 1, borderRadius: borderRadius.xl, gap: spacing.md },
  dialogTitle: { fontSize: 18, fontWeight: '800' },
  nameInput: { height: 48, borderWidth: 1, borderRadius: borderRadius.md, paddingHorizontal: spacing.md },
  dialogActions: { flexDirection: 'row', justifyContent: 'flex-end', gap: spacing.sm },
  dialogAction: { minHeight: 42, minWidth: 70, paddingHorizontal: spacing.md, borderRadius: borderRadius.md, justifyContent: 'center', alignItems: 'center' },
});

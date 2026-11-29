import React, { useEffect, useState } from 'react';
import { ActivityIndicator, FlatList, Modal, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import { Feather } from '@expo/vector-icons';

import { useToast } from '@/components/Toast';
import { getApiErrorMessage } from '@/lib/apiError';
import { useAppTheme } from '@/lib/ThemeProvider';
import { borderRadius, spacing } from '@/lib/theme';
import { useUiText } from '@/lib/useUiText';

import { addCardToCollection, createCollection, listCollections } from '../api/collectionApi';
import type { AddCollectionCardRequest, Collection } from '../types/collection';

type AddCardToCollectionModalProps = {
  visible: boolean;
  cardName: string;
  payload: AddCollectionCardRequest;
  onClose: () => void;
  onAdded?: () => void;
};

export function AddCardToCollectionModal({ visible, cardName, payload, onClose, onAdded }: AddCardToCollectionModalProps) {
  const ui = useUiText();
  const { theme } = useAppTheme();
  const toast = useToast();
  const [collections, setCollections] = useState<Collection[]>([]);
  const [newName, setNewName] = useState('');
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [showCreate, setShowCreate] = useState(false);

  useEffect(() => {
    if (!visible) return;
    setLoading(true);
    setShowCreate(false);
    setNewName('');
    listCollections()
      .then(setCollections)
      .catch((error) => toast.error(ui(getApiErrorMessage(error))))
      .finally(() => setLoading(false));
  }, [visible, toast, ui]);

  const addTo = async (collection: Collection) => {
    if (saving) return;
    setSaving(true);
    try {
      await addCardToCollection(collection.id, payload);
      toast.success(`${cardName} · ${ui('Added to collection')}: ${collection.name}`);
      onAdded?.();
      onClose();
    } catch (error) {
      toast.error(ui(getApiErrorMessage(error)));
    } finally {
      setSaving(false);
    }
  };

  const createAndAdd = async () => {
    if (!newName.trim() || saving) return;
    setSaving(true);
    try {
      const collection = await createCollection(newName.trim());
      setCollections((current) => [...current, collection].sort((a, b) => a.name.localeCompare(b.name)));
      setNewName('');
      setShowCreate(false);
      await addCardToCollection(collection.id, payload);
      toast.success(`${cardName} · ${ui('Added to collection')}: ${collection.name}`);
      onAdded?.();
      onClose();
    } catch (error) {
      toast.error(ui(getApiErrorMessage(error)));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal visible={visible} transparent animationType="fade" onRequestClose={onClose}>
      <View style={styles.backdrop}>
        <View style={[styles.panel, { backgroundColor: theme.surface, borderColor: theme.border }]}>
          <View style={styles.headingRow}>
            <View style={styles.headingText}>
              <Text style={[styles.title, { color: theme.text }]}>{ui('Choose a collection')}</Text>
              <Text style={[styles.subtitle, { color: theme.textSecondary }]} numberOfLines={1}>{cardName}</Text>
            </View>
            <Pressable onPress={onClose} hitSlop={10}>
              <Feather name="x" size={21} color={theme.textSecondary} />
            </Pressable>
          </View>

          {loading ? <ActivityIndicator color={theme.accent} style={styles.loading} /> : (
            <FlatList
              data={collections}
              keyExtractor={(item) => item.id}
              style={styles.collectionList}
              ListEmptyComponent={<Text style={[styles.emptyText, { color: theme.textSecondary }]}>{ui('No collections yet. Create one to add this card.')}</Text>}
              renderItem={({ item }) => (
                <Pressable
                  disabled={saving}
                  onPress={() => void addTo(item)}
                  style={({ pressed }) => [styles.collectionOption, { backgroundColor: theme.background, borderColor: theme.border, opacity: pressed || saving ? 0.7 : 1 }]}
                >
                  <Feather name="layers" size={18} color={theme.accent} />
                  <Text style={[styles.collectionName, { color: theme.text }]} numberOfLines={1}>{item.name}</Text>
                  <Feather name="arrow-right" size={17} color={theme.textSecondary} />
                </Pressable>
              )}
            />
          )}

          {showCreate ? (
            <View style={styles.createArea}>
              <TextInput
                autoFocus
                maxLength={100}
                value={newName}
                onChangeText={setNewName}
                placeholder={ui('Collection name')}
                placeholderTextColor={theme.textSecondary}
                style={[styles.nameInput, { color: theme.text, borderColor: theme.border }]}
              />
              <Pressable disabled={!newName.trim() || saving} onPress={() => void createAndAdd()} style={[styles.createButton, { backgroundColor: theme.accent, opacity: !newName.trim() || saving ? 0.5 : 1 }]}>
                {saving ? <ActivityIndicator size="small" color={theme.accentContrast} /> : <Text style={[styles.createButtonText, { color: theme.accentContrast }]}>{ui('Create and add card')}</Text>}
              </Pressable>
            </View>
          ) : (
            <Pressable onPress={() => setShowCreate(true)} style={[styles.newButton, { borderColor: theme.accent }]}>
              <Feather name="plus" size={17} color={theme.accent} />
              <Text style={[styles.newButtonText, { color: theme.accent }]}>{ui('Create a new collection')}</Text>
            </Pressable>
          )}
        </View>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  backdrop: { flex: 1, justifyContent: 'center', padding: spacing.lg, backgroundColor: 'rgba(0,0,0,0.68)' },
  panel: { maxHeight: '82%', borderWidth: 1, borderRadius: borderRadius.xl, padding: spacing.lg, gap: spacing.md },
  headingRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  headingText: { flex: 1, gap: 3 },
  title: { fontSize: 18, fontWeight: '800' },
  subtitle: { fontSize: 13 },
  loading: { paddingVertical: spacing.xl },
  collectionList: { flexGrow: 0 },
  collectionOption: { minHeight: 52, borderWidth: 1, borderRadius: borderRadius.md, paddingHorizontal: spacing.md, marginBottom: spacing.sm, flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  collectionName: { flex: 1, fontSize: 15, fontWeight: '600' },
  emptyText: { textAlign: 'center', paddingVertical: spacing.lg, lineHeight: 20 },
  newButton: { minHeight: 46, borderWidth: 1, borderRadius: borderRadius.md, alignItems: 'center', justifyContent: 'center', flexDirection: 'row', gap: spacing.sm },
  newButtonText: { fontWeight: '700' },
  createArea: { gap: spacing.sm },
  nameInput: { height: 46, borderWidth: 1, borderRadius: borderRadius.md, paddingHorizontal: spacing.md },
  createButton: { height: 46, borderRadius: borderRadius.md, justifyContent: 'center', alignItems: 'center' },
  createButtonText: { fontWeight: '800' },
});

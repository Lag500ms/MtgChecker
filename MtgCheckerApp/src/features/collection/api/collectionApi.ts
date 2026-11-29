import AsyncStorage from '@react-native-async-storage/async-storage';
import { apiClient } from '@/lib/apiClient';
import type {
  AddCollectionCardRequest,
  Collection,
  CollectionSummary,
  CollectionCard,
  UpdateCollectionCardRequest,
} from '../types/collection';

const ACTIVE_COLLECTION_KEY = 'mtgchecker.collection.active.v1';
let isCollectionDirty = false;
const listeners = new Set<() => void>();

export function markCollectionDirty(): void {
  isCollectionDirty = true;
  listeners.forEach((listener) => {
    try {
      listener();
    } catch {
    }
  });
}

export function isCollectionCacheDirty(): boolean {
  return isCollectionDirty;
}

export function clearCollectionDirty(): void {
  isCollectionDirty = false;
}

export function subscribeToCollectionChanges(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export async function listCollections(): Promise<Collection[]> {
  const { data } = await apiClient.get<Collection[]>('/collections');
  return data;
}

export async function createCollection(name: string): Promise<Collection> {
  const { data } = await apiClient.post<Collection>('/collections', { name });
  await setActiveCollectionId(data.id);
  markCollectionDirty();
  return data;
}

export async function getActiveCollectionId(): Promise<string> {
  const collections = await listCollections();
  if (collections.length === 0) throw new Error('No collection is available');
  const savedId = await AsyncStorage.getItem(ACTIVE_COLLECTION_KEY);
  const active = collections.find((collection) => collection.id === savedId) ?? collections[0];
  await setActiveCollectionId(active.id);
  return active.id;
}

export function setActiveCollectionId(collectionId: string): Promise<void> {
  return AsyncStorage.setItem(ACTIVE_COLLECTION_KEY, collectionId);
}

export async function getCollectionSummary(collectionId: string): Promise<CollectionSummary> {
  const { data } = await apiClient.get<CollectionSummary>(`/collections/${collectionId}/summary`);
  return data;
}

export async function addCardToSelectedCollection(payload: AddCollectionCardRequest): Promise<CollectionCard> {
  const collectionId = await getActiveCollectionId();
  const { data } = await apiClient.post<CollectionCard>(`/collections/${collectionId}/cards`, payload);
  markCollectionDirty();
  return data;
}

export async function updateCollectionCardQuantity(
  collectionId: string,
  id: string,
  payload: UpdateCollectionCardRequest,
): Promise<CollectionCard> {
  const { data } = await apiClient.put<CollectionCard>(`/collections/${collectionId}/cards/${id}`, payload);
  markCollectionDirty();
  return data;
}

export async function deleteCollectionCard(collectionId: string, id: string): Promise<void> {
  await apiClient.delete(`/collections/${collectionId}/cards/${id}`);
  markCollectionDirty();
}

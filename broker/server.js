const express = require('express');
const cors = require('cors');
const morgan = require('morgan');

const app = express();
const PORT = process.env.PORT || 3000;

app.use(cors());
app.use(express.json());
app.use(morgan('dev'));

// In-memory store for slots.
// Map<slotId, Array<{ encryptedPayload, timestamp }>>
const slots = new Map();

// Expiry time for slot entries (e.g., 2 hours).
const ENTRY_TTL_MS = 2 * 60 * 60 * 1000;

// Helper to clean up expired entries for all slots, and remove empty slots.
function cleanupExpired() {
  const now = Date.now();
  for (const [slotId, entries] of slots.entries()) {
    const fresh = entries.filter(e => now - e.timestamp < ENTRY_TTL_MS);
    if (fresh.length === 0) {
      slots.delete(slotId);
    } else {
      slots.set(slotId, fresh);
    }
  }
}

// Clean up periodically every 15 minutes.
setInterval(cleanupExpired, 15 * 60 * 1000);

// Endpoint to publish an encrypted prefix payload
app.post('/api/proximity', (req, res) => {
  cleanupExpired();
  
  const { slotId, encryptedPayload } = req.body;
  if (!slotId || !encryptedPayload) {
    return res.status(400).json({ error: 'Missing slotId or encryptedPayload' });
  }

  let entries = slots.get(slotId) || [];
  
  // Clean up expired ones for this specific slot immediately
  const now = Date.now();
  entries = entries.filter(e => now - e.timestamp < ENTRY_TTL_MS);

  // Avoid duplicate submissions of the exact same encrypted payload within the slot
  const exists = entries.some(e => e.encryptedPayload === encryptedPayload);
  if (!exists) {
    // Keep max 5 entries per slot (usually only 2 users ever share a slot, but allows minor variance)
    if (entries.length >= 5) {
      entries.shift();
    }
    entries.push({
      encryptedPayload,
      timestamp: now
    });
    slots.set(slotId, entries);
    console.log(`[Proximity] Registered payload for slot ${slotId}. Total entries: ${entries.length}`);
  }

  res.status(200).json({ success: true, count: entries.length });
});

// Endpoint to retrieve active payloads for a slot
app.get('/api/proximity/:slotId', (req, res) => {
  cleanupExpired();

  const { slotId } = req.params;
  const entries = slots.get(slotId) || [];
  
  // Filter for fresh ones just in case
  const now = Date.now();
  const freshEntries = entries.filter(e => now - e.timestamp < ENTRY_TTL_MS);

  // Just return the payloads, without timestamps
  res.status(200).json({
    slotId,
    payloads: freshEntries.map(e => e.encryptedPayload)
  });
});

// Status check endpoint
app.get('/status', (req, res) => {
  res.json({
    status: 'online',
    activeSlots: slots.size,
    timestamp: new Date().toISOString()
  });
});

app.listen(PORT, '0.0.0.0', () => {
  console.log(`===================================================`);
  console.log(` Kozi Proximity Broker running on http://0.0.0.0:${PORT}`);
  console.log(`===================================================`);
});

import { memo, useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { useAuth } from '../context/AuthContext';

const CATEGORY_OPTIONS = [
  { value: 'COMPLETED_COURSE', label: 'Completed Course' },
  { value: 'CERTIFICATION', label: 'Certification' },
  { value: 'HACKATHON_COMPETITION', label: 'Hackathon & Competition' },
  { value: 'AWARD_ACHIEVEMENT', label: 'Award & Achievement' },
  { value: 'INTERNSHIP_EXPERIENCE', label: 'Internship & Experience' },
  { value: 'COMPLETED_PROJECT', label: 'Completed Project' },
  { value: 'LEARNING_MILESTONE', label: 'Learning Milestone' },
];

const EMPTY_ACCOMPLISHMENT_FORM = {
  title: '',
  category: 'COMPLETED_COURSE',
  description: '',
  date: new Date().toISOString().slice(0, 10),
  tagsText: '',
  result: '',
  externalUrl: '',
  certificateUrl: '',
  highlighted: false,
};

function openCertificate(certificateUrl) {
  if (!certificateUrl) return;
  if (certificateUrl.startsWith('data:')) {
    try {
      const [header, b64] = certificateUrl.split(',');
      const mimeMatch = header.match(/data:([^;]+);base64/i);
      const mime = mimeMatch ? mimeMatch[1] : 'application/pdf';
      const binary = window.atob(b64);
      const bytes = new Uint8Array(binary.length);
      for (let i = 0; i < binary.length; i += 1) {
        bytes[i] = binary.charCodeAt(i);
      }
      const blob = new Blob([bytes], { type: mime });
      const blobUrl = URL.createObjectURL(blob);
      window.open(blobUrl, '_blank', 'noopener,noreferrer');
      window.setTimeout(() => URL.revokeObjectURL(blobUrl), 60_000);
      return;
    } catch {
      // fallback below
    }
  }
  window.open(certificateUrl, '_blank', 'noopener,noreferrer');
}

function getInitials(name) {
  const parts = (name || '').trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return 'U';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

function formatAccountDate(iso) {
  if (!iso) return '—';
  try {
    return new Date(iso).toLocaleDateString(undefined, {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
    });
  } catch {
    return '—';
  }
}

function buildCurvePath(isLeft, isFirst, isLast) {
  const targetX = isLeft ? 24 : 72;
  const startY = isFirst ? 16 : 0;
  const endY = isLast ? 84 : 100;

  if (isFirst && isLast) {
    return `M 48 18 C 36 26, ${targetX} 36, ${targetX} 50 C ${targetX} 64, 36 74, 48 82`;
  }
  if (isFirst) {
    return `M 48 ${startY} C 36 26, ${targetX} 34, ${targetX} 50 C ${targetX} 72, 48 80, 48 ${endY}`;
  }
  if (isLast) {
    return `M 48 ${startY} C 48 20, ${targetX} 28, ${targetX} 50 C ${targetX} 66, 36 74, 48 ${endY}`;
  }
  return `M 48 0 C 48 20, ${targetX} 28, ${targetX} 50 C ${targetX} 72, 48 80, 48 100`;
}

const WindingTimelineCard = memo(function WindingTimelineCard({ entry, index, isFirst, isLast, onEdit, onDelete, deletingId }) {
  const rowRef = useRef(null);
  const [visible, setVisible] = useState(() => typeof IntersectionObserver === 'undefined');

  useEffect(() => {
    const el = rowRef.current;
    if (!el || typeof IntersectionObserver === 'undefined') {
      setVisible(true);
      return undefined;
    }
    const observer = new IntersectionObserver(
      (obs) => {
        if (obs.some((o) => o.isIntersecting)) {
          setVisible(true);
          observer.disconnect();
        }
      },
      { threshold: 0.12 }
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  const isLeft = index % 2 === 0;
  const isPlatform = entry.source === 'PLATFORM';
  const spinePath = buildCurvePath(isLeft, isFirst, isLast);

  const cardElement = (
    <article
      className={[
        'winding-card',
        entry.highlighted ? 'winding-card--highlighted' : '',
        isPlatform ? 'winding-card--platform' : '',
      ]
        .filter(Boolean)
        .join(' ')}
    >
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.45rem', flexWrap: 'wrap', marginBottom: '0.45rem' }}>
        <span style={{ fontSize: '0.8rem', fontWeight: 700, color: 'var(--emerald-800)', letterSpacing: '0.03em', textTransform: 'uppercase' }}>
          {entry.displayDate}
        </span>
        <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap', alignItems: 'center' }}>
          <span className={`badge ${isPlatform ? 'badge-neutral' : 'badge-untested'}`}>
            {isPlatform ? 'Platform Milestone' : entry.categoryLabel}
          </span>
          {entry.highlighted && (
            <span className="badge badge-demonstrated">Highlighted</span>
          )}
        </div>
      </div>

      <h3 style={{ margin: '0 0 0.25rem', fontSize: '1.08rem', color: 'var(--emerald-900)', lineHeight: 1.3 }}>
        {entry.title}
      </h3>

      <p className="winding-card-desc" title={entry.description}>
        {entry.description}
      </p>

      {(entry.result || (entry.tags && entry.tags.length > 0)) && (
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.35rem', alignItems: 'center', marginBottom: entry.externalUrl || entry.internalRoute || entry.editable ? '0.65rem' : 0 }}>
          {entry.result && (
            <span className="badge badge-demonstrated">{entry.result}</span>
          )}
          {(entry.tags || []).map((tag) => (
            <span key={tag} className="badge badge-neutral" style={{ fontWeight: 600 }}>
              {tag}
            </span>
          ))}
        </div>
      )}

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem' }}>
        <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
          {entry.certificateUrl && (
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => openCertificate(entry.certificateUrl)}
            >
              View Certificate ↗
            </button>
          )}
          {entry.externalUrl && (
            <a
              href={entry.externalUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="btn btn-outline btn-sm"
            >
              External Link ↗
            </a>
          )}
          {entry.internalRoute && (
            <Link to={entry.internalRoute} className="btn btn-secondary btn-sm">
              View Evidence →
            </Link>
          )}
        </div>

        {entry.editable && entry.accomplishmentId && (
          <div style={{ display: 'flex', gap: '0.4rem' }}>
            <button type="button" className="btn btn-outline btn-sm" onClick={() => onEdit(entry)}>
              Edit
            </button>
            <button
              type="button"
              className="btn btn-outline btn-sm"
              style={{ color: 'var(--danger-fg)', borderColor: '#fecaca' }}
              onClick={() => onDelete(entry.accomplishmentId)}
              disabled={deletingId === entry.accomplishmentId}
            >
              {deletingId === entry.accomplishmentId ? 'Removing...' : 'Delete'}
            </button>
          </div>
        )}
      </div>
    </article>
  );

  return (
    <div
      ref={rowRef}
      className={`winding-timeline-item ${isLeft ? 'is-left' : 'is-right'} ${visible ? 'is-visible' : ''}`}
    >
      <div className={`winding-timeline-slot ${isLeft ? 'winding-timeline-slot--left' : 'winding-timeline-slot--empty'}`}>
        {isLeft ? cardElement : null}
      </div>

      <div className="winding-spine-cell" aria-hidden="true">
        <svg className="winding-spine-svg" viewBox="0 0 96 100" preserveAspectRatio="none">
          <path
            d={spinePath}
            fill="none"
            stroke="var(--emerald-600)"
            strokeOpacity="0.45"
            strokeWidth="2.5"
            vectorEffect="non-scaling-stroke"
          />
        </svg>
        <div className="winding-spine-mobile-line" />
        <div className="winding-connector-arm" />
        <div className={`winding-marker ${entry.highlighted ? 'winding-marker--highlighted' : ''}`} />
      </div>

      <div className={`winding-timeline-slot ${!isLeft ? 'winding-timeline-slot--right' : 'winding-timeline-slot--empty'}`}>
        {!isLeft ? cardElement : null}
      </div>
    </div>
  );
});

export default function ProfilePage() {
  const { updateUserSummary } = useAuth();
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [statusMessage, setStatusMessage] = useState('');

  // Timeline filters
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [sourceFilter, setSourceFilter] = useState('ALL');

  // Edit profile modal
  const [editProfileOpen, setEditProfileOpen] = useState(false);
  const [profileForm, setProfileForm] = useState({
    fullName: '',
    profilePhotoUrl: '',
    targetRoleId: '',
  });
  const [savingProfile, setSavingProfile] = useState(false);
  const [profileModalError, setProfileModalError] = useState('');

  // Accomplishment modal
  const [accModalOpen, setAccModalOpen] = useState(false);
  const [editingAccId, setEditingAccId] = useState(null);
  const [accForm, setAccForm] = useState(EMPTY_ACCOMPLISHMENT_FORM);
  const [savingAcc, setSavingAcc] = useState(false);
  const [accModalError, setAccModalError] = useState('');
  const [deletingId, setDeletingId] = useState(null);

  const loadProfile = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await api.getProfile();
      setData(res);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadProfile();
  }, []);

  const filteredTimeline = useMemo(() => {
    const entries = data?.timeline || [];
    return entries.filter((item) => {
      if (categoryFilter !== 'ALL' && item.category !== categoryFilter) {
        return false;
      }
      if (sourceFilter !== 'ALL' && item.source !== sourceFilter) {
        return false;
      }
      return true;
    });
  }, [data, categoryFilter, sourceFilter]);

  const openEditProfile = () => {
    if (!data?.profile) return;
    setProfileForm({
      fullName: data.profile.fullName || '',
      profilePhotoUrl: data.profile.profilePhotoUrl || '',
      targetRoleId: data.profile.primaryRoleId ? String(data.profile.primaryRoleId) : '',
    });
    setProfileModalError('');
    setEditProfileOpen(true);
  };

  const handlePhotoFileChange = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!['image/png', 'image/jpeg', 'image/jpg', 'image/webp'].includes(file.type)) {
      setProfileModalError('Please choose a PNG, JPG, or WebP image file.');
      return;
    }
    if (file.size > 170 * 1024) {
      setProfileModalError('Please upload an image under 170 KB (or paste an https:// image URL).');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      setProfileModalError('');
      setProfileForm((prev) => ({ ...prev, profilePhotoUrl: String(reader.result || '') }));
    };
    reader.readAsDataURL(file);
  };

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    setSavingProfile(true);
    setProfileModalError('');
    setStatusMessage('');
    try {
      const updated = await api.updateProfile({
        fullName: profileForm.fullName,
        profilePhotoUrl: profileForm.profilePhotoUrl || null,
        targetRoleId: profileForm.targetRoleId ? Number(profileForm.targetRoleId) : null,
      });
      setData(updated);
      updateUserSummary({
        id: updated.profile.id,
        fullName: updated.profile.fullName,
        email: updated.profile.email,
        userRole: updated.profile.userRole,
      });
      setEditProfileOpen(false);
      setStatusMessage('Profile and active career goal updated.');
    } catch (err) {
      setProfileModalError(err.message);
    } finally {
      setSavingProfile(false);
    }
  };

  const openCreateAccomplishment = () => {
    setEditingAccId(null);
    setAccForm({
      ...EMPTY_ACCOMPLISHMENT_FORM,
      date: new Date().toISOString().slice(0, 10),
    });
    setAccModalError('');
    setAccModalOpen(true);
  };

  const openEditAccomplishment = (entry) => {
    setEditingAccId(entry.accomplishmentId);
    setAccForm({
      title: entry.title || '',
      category: entry.category || 'COMPLETED_COURSE',
      description: entry.description || '',
      date: entry.date || new Date().toISOString().slice(0, 10),
      tagsText: (entry.tags || []).join(', '),
      result: entry.result || '',
      externalUrl: entry.externalUrl || '',
      certificateUrl: entry.certificateUrl || '',
      highlighted: Boolean(entry.highlighted),
    });
    setAccModalError('');
    setAccModalOpen(true);
  };

  const handleCertificateFileChange = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!['application/pdf', 'image/png', 'image/jpeg', 'image/jpg', 'image/webp'].includes(file.type)) {
      setAccModalError('Certificate must be a PDF, PNG, JPG, or WebP file (or paste an https:// link).');
      return;
    }
    if (file.size > 520 * 1024) {
      setAccModalError('Certificate file must be under 520 KB (or paste an external https:// certificate URL).');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      setAccModalError('');
      setAccForm((prev) => ({ ...prev, certificateUrl: String(reader.result || '') }));
    };
    reader.readAsDataURL(file);
  };

  const handleSaveAccomplishment = async (e) => {
    e.preventDefault();
    setSavingAcc(true);
    setAccModalError('');
    setStatusMessage('');

    const tags = accForm.tagsText
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);

    const payload = {
      title: accForm.title.trim(),
      category: accForm.category,
      description: accForm.description.trim(),
      date: accForm.date.trim(),
      tags,
      result: accForm.result.trim() || null,
      externalUrl: accForm.externalUrl.trim() || null,
      certificateUrl: accForm.certificateUrl.trim() || null,
      highlighted: Boolean(accForm.highlighted),
    };

    try {
      if (editingAccId) {
        await api.updateAccomplishment(editingAccId, payload);
        setStatusMessage('Accomplishment updated on your timeline.');
      } else {
        await api.createAccomplishment(payload);
        setStatusMessage('Accomplishment added to your timeline.');
      }
      setAccModalOpen(false);
      const refreshed = await api.getProfile();
      setData(refreshed);
    } catch (err) {
      setAccModalError(err.message);
    } finally {
      setSavingAcc(false);
    }
  };

  const handleDeleteAccomplishment = async (accomplishmentId) => {
    setDeletingId(accomplishmentId);
    setError('');
    setStatusMessage('');
    try {
      await api.deleteAccomplishment(accomplishmentId);
      const refreshed = await api.getProfile();
      setData(refreshed);
      setStatusMessage('Accomplishment removed from your timeline.');
    } catch (err) {
      setError(err.message);
    } finally {
      setDeletingId(null);
    }
  };

  if (loading) {
    return <div className="card">Loading profile and timeline...</div>;
  }

  if (error && !data) {
    return (
      <div className="card">
        <div className="alert alert-error">{error}</div>
        <button type="button" className="btn btn-primary" onClick={loadProfile}>
          Retry
        </button>
      </div>
    );
  }

  const profile = data?.profile;
  const summary = data?.summary;

  return (
    <div>
      {error && <div className="alert alert-error">{error}</div>}
      {statusMessage && <div className="alert alert-success">{statusMessage}</div>}

      {/* 1. Minimal Profile Information Card */}
      <section className="card profile-header-card" aria-label="Profile Information">
        <div className="profile-identity">
          <div className="profile-avatar" aria-label="Profile avatar">
            {profile?.profilePhotoUrl ? (
              <img src={profile.profilePhotoUrl} alt={profile.fullName} />
            ) : (
              <span>{getInitials(profile?.fullName)}</span>
            )}
          </div>

          <div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
              <h1 style={{ margin: 0, fontSize: '1.5rem', color: 'var(--emerald-900)' }}>
                {profile?.fullName}
              </h1>
              {profile?.primaryRoleTitle && (
                <span className="badge badge-demonstrated">{profile.primaryRoleTitle}</span>
              )}
            </div>
            <div style={{ color: 'var(--text-muted)', fontSize: '0.92rem', marginTop: '0.2rem' }}>
              {profile?.email} · Member since {formatAccountDate(profile?.createdAt)}
            </div>
          </div>
        </div>

        <div style={{ display: 'flex', gap: '0.55rem', flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-secondary" onClick={openEditProfile}>
            Edit Profile
          </button>
          <button type="button" className="btn btn-primary" onClick={openCreateAccomplishment}>
            + Add Accomplishment
          </button>
        </div>
      </section>

      {/* 2. Compact Career Progress Summary */}
      <section className="card" style={{ marginTop: '1rem' }} aria-label="Career Progress Summary">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '0.75rem' }}>
          <h2 style={{ margin: 0, fontSize: '1.12rem', color: 'var(--emerald-900)' }}>
            Career Progress Summary
          </h2>
          <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
            <Link to="/" className="btn btn-outline btn-sm">Roles &amp; Assessments</Link>
            <Link to="/roadmap" className="btn btn-outline btn-sm">Learning Roadmap</Link>
            <Link to="/job-analyzer" className="btn btn-outline btn-sm">Job Analyzer</Link>
          </div>
        </div>

        <div className="grid-4">
          <div className="profile-summary-stat">
            <div className="profile-summary-label">Selected Career Role</div>
            <div className="profile-summary-value" style={{ fontSize: '1.05rem' }}>
              {summary?.currentRoleTitle || 'Not selected'}
            </div>
          </div>

          <div className="profile-summary-stat">
            <div className="profile-summary-label">Latest Readiness Score</div>
            <div className="profile-summary-value">
              {summary?.latestReadinessScore !== null && summary?.latestReadinessScore !== undefined
                ? `${Number(summary.latestReadinessScore).toFixed(1)}%`
                : 'No completed attempt'}
            </div>
            {summary?.latestReadinessLabel && (
              <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: '0.15rem' }}>
                {summary.latestReadinessLabel}
              </div>
            )}
          </div>

          <div className="profile-summary-stat">
            <div className="profile-summary-label">Completed Assessments</div>
            <div className="profile-summary-value">{summary?.completedAssessments ?? 0}</div>
          </div>

          <div className="profile-summary-stat">
            <div className="profile-summary-label">Completed Modules</div>
            <div className="profile-summary-value">{summary?.completedLearningModules ?? 0}</div>
          </div>
        </div>
      </section>

      {/* 3. Achievements & Completed Accomplishments — Winding Vertical Timeline */}
      <section className="card" style={{ marginTop: '1rem' }} aria-label="Accomplishments Timeline">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '0.85rem' }}>
          <div>
            <h2 style={{ margin: 0, fontSize: '1.22rem', color: 'var(--emerald-900)' }}>
              Achievements &amp; Accomplishments Timeline
            </h2>
            <p style={{ margin: '0.25rem 0 0', color: 'var(--text-muted)', fontSize: '0.9rem' }}>
              Chronological record of external courses, certificates, hackathons, and projects alongside full skills achieved on SkillGap Simulator.
            </p>
          </div>

          <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
            <select
              aria-label="Filter by source"
              className="select"
              style={{ width: 'auto', minWidth: 165 }}
              value={sourceFilter}
              onChange={(e) => setSourceFilter(e.target.value)}
            >
              <option value="ALL">All Sources ({(data?.timeline || []).length})</option>
              <option value="USER">Your Entries</option>
              <option value="PLATFORM">Platform Milestones</option>
            </select>

            <select
              aria-label="Filter by category"
              className="select"
              style={{ width: 'auto', minWidth: 195 }}
              value={categoryFilter}
              onChange={(e) => setCategoryFilter(e.target.value)}
            >
              <option value="ALL">All Categories</option>
              {CATEGORY_OPTIONS.map((c) => (
                <option key={c.value} value={c.value}>{c.label}</option>
              ))}
            </select>
          </div>
        </div>

        {filteredTimeline.length === 0 ? (
          <div className="alert alert-info" style={{ marginTop: '1rem', marginBottom: 0 }}>
            <strong>No timeline accomplishments recorded yet.</strong> Add a completed course, certification, hackathon, project, internship, or finish an assessment/module in SkillGap Simulator to populate your verified timeline.
          </div>
        ) : (
          <div className="winding-timeline">
            {filteredTimeline.map((entry, idx) => (
              <WindingTimelineCard
                key={entry.entryKey}
                entry={entry}
                index={idx}
                isFirst={idx === 0}
                isLast={idx === filteredTimeline.length - 1}
                onEdit={openEditAccomplishment}
                onDelete={handleDeleteAccomplishment}
                deletingId={deletingId}
              />
            ))}
          </div>
        )}
      </section>

      {/* Edit Profile Modal */}
      {editProfileOpen && (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-label="Edit Profile">
          <div className="card modal-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
              <h2 style={{ margin: 0, color: 'var(--emerald-900)', fontSize: '1.2rem' }}>Edit Profile</h2>
              <button type="button" className="btn btn-outline btn-sm" onClick={() => setEditProfileOpen(false)}>
                Close
              </button>
            </div>

            {profileModalError && <div className="alert alert-error">{profileModalError}</div>}

            <form onSubmit={handleSaveProfile}>
              <div style={{ marginBottom: '0.85rem' }}>
                <label htmlFor="profile-name" style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                  Full Name *
                </label>
                <input
                  id="profile-name"
                  className="input"
                  value={profileForm.fullName}
                  onChange={(e) => setProfileForm((p) => ({ ...p, fullName: e.target.value }))}
                  required
                  minLength={2}
                  maxLength={120}
                />
              </div>

              <div style={{ marginBottom: '0.85rem' }}>
                <label htmlFor="profile-email-ro" style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                  Email Address (Read-Only)
                </label>
                <input
                  id="profile-email-ro"
                  className="input"
                  value={profile?.email || ''}
                  readOnly
                  disabled
                  style={{ background: '#f1f5f4', color: 'var(--text-muted)' }}
                />
              </div>

              <div style={{ marginBottom: '0.85rem' }}>
                <label htmlFor="profile-role" style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                  Active Career Goal
                </label>
                <select
                  id="profile-role"
                  className="select"
                  value={profileForm.targetRoleId}
                  onChange={(e) => setProfileForm((p) => ({ ...p, targetRoleId: e.target.value }))}
                >
                  <option value="">Keep current / select later</option>
                  {(data?.availableRoles || []).map((r) => (
                    <option key={r.id} value={r.id}>
                      {r.title} ({r.category})
                    </option>
                  ))}
                </select>
                <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: '0.25rem' }}>
                  Switching your career goal preserves all completed assessments and roadmap progress from previous roles.
                </div>
              </div>

              <div style={{ marginBottom: '0.85rem' }}>
                <label htmlFor="profile-photo-url" style={{ display: 'block', fontWeight: 600, marginBottom: '0.3rem' }}>
                  Profile Photo URL (https://) or Upload Image
                </label>
                <input
                  id="profile-photo-url"
                  className="input"
                  value={profileForm.profilePhotoUrl}
                  onChange={(e) => setProfileForm((p) => ({ ...p, profilePhotoUrl: e.target.value }))}
                  placeholder="https://example.com/photo.jpg (leave blank for initials)"
                />
                <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap', marginTop: '0.45rem' }}>
                  <input
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    onChange={handlePhotoFileChange}
                    aria-label="Upload profile photo"
                    style={{ fontSize: '0.84rem' }}
                  />
                  {profileForm.profilePhotoUrl && (
                    <button
                      type="button"
                      className="btn btn-outline btn-sm"
                      onClick={() => setProfileForm((p) => ({ ...p, profilePhotoUrl: '' }))}
                    >
                      Remove Photo
                    </button>
                  )}
                </div>
              </div>

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setEditProfileOpen(false)}>
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={savingProfile}>
                  {savingProfile ? 'Saving...' : 'Save Changes'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Add / Edit Accomplishment Modal */}
      {accModalOpen && (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-label={editingAccId ? 'Edit Accomplishment' : 'Add Accomplishment'}>
          <div className="card modal-card modal-card--wide">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
              <h2 style={{ margin: 0, color: 'var(--emerald-900)', fontSize: '1.2rem' }}>
                {editingAccId ? 'Edit Accomplishment' : 'Add Verified Accomplishment'}
              </h2>
              <button type="button" className="btn btn-outline btn-sm" onClick={() => setAccModalOpen(false)}>
                Close
              </button>
            </div>

            {accModalError && <div className="alert alert-error">{accModalError}</div>}

            <form onSubmit={handleSaveAccomplishment}>
              <div className="grid-2" style={{ gap: '0.75rem', marginBottom: '0.75rem' }}>
                <div>
                  <label htmlFor="acc-title" style={{ display: 'block', fontWeight: 600, marginBottom: '0.25rem' }}>
                    Title *
                  </label>
                  <input
                    id="acc-title"
                    className="input"
                    value={accForm.title}
                    onChange={(e) => setAccForm((f) => ({ ...f, title: e.target.value }))}
                    placeholder="e.g., AWS Cloud Practitioner Certification"
                    required
                    minLength={2}
                    maxLength={180}
                  />
                </div>

                <div>
                  <label htmlFor="acc-category" style={{ display: 'block', fontWeight: 600, marginBottom: '0.25rem' }}>
                    Category *
                  </label>
                  <select
                    id="acc-category"
                    className="select"
                    value={accForm.category}
                    onChange={(e) => setAccForm((f) => ({ ...f, category: e.target.value }))}
                  >
                    {CATEGORY_OPTIONS.map((c) => (
                      <option key={c.value} value={c.value}>{c.label}</option>
                    ))}
                  </select>
                </div>
              </div>

              <div className="grid-2" style={{ gap: '0.75rem', marginBottom: '0.75rem' }}>
                <div>
                  <label htmlFor="acc-date" style={{ display: 'block', fontWeight: 600, marginBottom: '0.25rem' }}>
                    Completion Date *
                  </label>
                  <input
                    id="acc-date"
                    type="date"
                    className="input"
                    value={accForm.date}
                    onChange={(e) => setAccForm((f) => ({ ...f, date: e.target.value }))}
                    required
                  />
                </div>

                <div>
                  <label htmlFor="acc-result" style={{ display: 'block', fontWeight: 600, marginBottom: '0.25rem' }}>
                    Result / Status (optional)
                  </label>
                  <input
                    id="acc-result"
                    className="input"
                    value={accForm.result}
                    onChange={(e) => setAccForm((f) => ({ ...f, result: e.target.value }))}
                    placeholder="e.g., Finalist, Certified, Completed"
                    maxLength={120}
                  />
                </div>
              </div>

              <div style={{ marginBottom: '0.75rem' }}>
                <label htmlFor="acc-desc" style={{ display: 'block', fontWeight: 600, marginBottom: '0.25rem' }}>
                  Short Description (1–2 concise lines) *
                </label>
                <textarea
                  id="acc-desc"
                  className="textarea"
                  rows={2}
                  value={accForm.description}
                  onChange={(e) => setAccForm((f) => ({ ...f, description: e.target.value }))}
                  placeholder="Summarize what you built, learned, or achieved."
                  required
                  minLength={4}
                  maxLength={500}
                />
              </div>

              <div className="grid-2" style={{ gap: '0.75rem', marginBottom: '0.75rem' }}>
                <div>
                  <label htmlFor="acc-tags" style={{ display: 'block', fontWeight: 600, marginBottom: '0.25rem' }}>
                    Tags (comma-separated)
                  </label>
                  <input
                    id="acc-tags"
                    className="input"
                    value={accForm.tagsText}
                    onChange={(e) => setAccForm((f) => ({ ...f, tagsText: e.target.value }))}
                    placeholder="e.g., Java, Spring Boot, FinTech"
                  />
                </div>

                <div>
                  <label htmlFor="acc-url" style={{ display: 'block', fontWeight: 600, marginBottom: '0.25rem' }}>
                    External Course / Project Link (optional)
                  </label>
                  <input
                    id="acc-url"
                    type="url"
                    className="input"
                    value={accForm.externalUrl}
                    onChange={(e) => setAccForm((f) => ({ ...f, externalUrl: e.target.value }))}
                    placeholder="https://..."
                    maxLength={500}
                  />
                </div>
              </div>

              <div style={{ marginBottom: '0.75rem' }}>
                <label htmlFor="acc-cert-url" style={{ display: 'block', fontWeight: 600, marginBottom: '0.25rem' }}>
                  Certificate URL or File Attachment (optional — if available)
                </label>
                <input
                  id="acc-cert-url"
                  className="input"
                  value={accForm.certificateUrl.startsWith('data:') ? 'Certificate file attached (ready to save)' : accForm.certificateUrl}
                  readOnly={accForm.certificateUrl.startsWith('data:')}
                  onChange={(e) => setAccForm((f) => ({ ...f, certificateUrl: e.target.value }))}
                  placeholder="https://... (verification link) or upload PDF / PNG / JPG below"
                />
                <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap', marginTop: '0.45rem' }}>
                  <input
                    type="file"
                    accept="application/pdf,image/png,image/jpeg,image/webp"
                    onChange={handleCertificateFileChange}
                    aria-label="Upload certificate file"
                    style={{ fontSize: '0.84rem' }}
                  />
                  {accForm.certificateUrl && (
                    <button
                      type="button"
                      className="btn btn-outline btn-sm"
                      onClick={() => setAccForm((f) => ({ ...f, certificateUrl: '' }))}
                    >
                      Remove Certificate
                    </button>
                  )}
                </div>
              </div>

              <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', fontSize: '0.9rem', marginBottom: '1rem', cursor: 'pointer' }}>
                <input
                  type="checkbox"
                  checked={accForm.highlighted}
                  onChange={(e) => setAccForm((f) => ({ ...f, highlighted: e.target.checked }))}
                />
                <span>Highlight as a key achievement on the timeline</span>
              </label>

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setAccModalOpen(false)}>
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={savingAcc}>
                  {savingAcc ? 'Saving...' : editingAccId ? 'Save Changes' : 'Add to Timeline'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}

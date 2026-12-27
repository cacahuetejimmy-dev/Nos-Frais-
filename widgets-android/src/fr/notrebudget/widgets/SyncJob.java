package fr.notrebudget.widgets;

import android.app.job.*;
import android.content.*;

public class SyncJob extends JobService {
  /** toutes les 15 minutes, le minimum permis par Android */
  static void programmer(Context c) {
    JobScheduler j = c.getSystemService(JobScheduler.class);
    if (j.getPendingJob(1) == null) j.schedule(new JobInfo.Builder(1, new ComponentName(c, SyncJob.class)).setPeriodic(15 * 60000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
  }
  /** tout de suite, ou dès que le réseau revient */
  static void bientot(Context c, boolean vite) {
    JobScheduler j = c.getSystemService(JobScheduler.class);
    if (vite && android.os.Build.VERSION.SDK_INT >= 31) try { if (j.schedule(tache(c).setExpedited(true).build()) == JobScheduler.RESULT_SUCCESS) return; } catch (RuntimeException e) { /* quota épuisé : tâche ordinaire */ }
    j.schedule(tache(c).build());
  }
  private static JobInfo.Builder tache(Context c) { return new JobInfo.Builder(2, new ComponentName(c, SyncJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setBackoffCriteria(30000, JobInfo.BACKOFF_POLICY_EXPONENTIAL).setPersisted(true); }
  @Override public boolean onStartJob(final JobParameters p) {
    new Thread() { public void run() { boolean ok = Echange.faire(SyncJob.this); Dessin.tout(SyncJob.this); jobFinished(p, !ok && p.getJobId() == 2); } }.start(); return true;
  }
  @Override public boolean onStopJob(JobParameters p) { return p.getJobId() == 2; }
}

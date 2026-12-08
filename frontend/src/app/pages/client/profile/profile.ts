import { Component } from '@angular/core';
import { ProfileTabs } from './profile-tabs';
import { PageHeader } from '../../../shared/cyber';

/** Interface 1 — Profil Client (Membre 1). */
@Component({
  selector: 'cg-profile-page',
  imports: [ProfileTabs, PageHeader],
  template: `
    <div class="page">
      <cg-page-header icon="user" path="profile" command="whoami" title="Mon profil"
                      subtitle="Informations personnelles, sécurité du compte et préférences." />
      <cg-profile-tabs />
    </div>`
})
export class ProfilePage {}

import { Component, inject } from '@angular/core';
import Keycloak from 'keycloak-js';

@Component({
  selector: 'app-home',
  standalone: false,
  templateUrl: './home.html'
})
export class Home {
  protected keycloak = inject(Keycloak);

  get roles(): string[] {
    return (this.keycloak.realmAccess?.roles ?? []).filter(r => r === 'CLIENT' || r === 'CONSEILLER');
  }
}

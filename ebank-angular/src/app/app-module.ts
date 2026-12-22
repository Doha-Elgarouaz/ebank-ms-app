import { NgModule, provideBrowserGlobalErrorListeners } from '@angular/core';
import { BrowserModule } from '@angular/platform-browser';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  provideKeycloak,
  includeBearerTokenInterceptor,
  createInterceptorCondition,
  IncludeBearerTokenCondition,
  INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG
} from 'keycloak-angular';
import { AppRoutingModule } from './app-routing-module';
import { App } from './app';
import { Home } from './pages/home/home';
import { FormsModule } from '@angular/forms';
import { MesDemandes } from './pages/mes-demandes/mes-demandes';
import { Conseiller } from './pages/conseiller/conseiller';
import { Dashboard } from './pages/dashboard/dashboard';
import { OperationsAnalytics } from './pages/operations-analytics/operations-analytics';

@NgModule({
  declarations: [App, Home, MesDemandes, Conseiller, Dashboard, OperationsAnalytics],
  imports: [BrowserModule, FormsModule, AppRoutingModule],
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withInterceptors([includeBearerTokenInterceptor])),
    provideKeycloak({
      config: {
        url: 'http://localhost:8180',
        realm: 'ebank-realm',
        clientId: 'ebank-angular'
      },
      initOptions: {
        onLoad: 'login-required'
      }
    }),
    {
      provide: INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG,
      useValue: [
        createInterceptorCondition<IncludeBearerTokenCondition>({
          urlPattern: /^(http:\/\/localhost:9999)(\/.*)?$/i
        })
      ]
    }
  ],
  bootstrap: [App]
})
export class AppModule {}

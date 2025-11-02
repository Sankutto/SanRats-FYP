import React, { createContext, useContext, useState, useEffect, ReactNode } from 'react';
import type { User, AuthTokens, LoginCredentials } from '@sanrats/types';
import { storage } from '@sanrats/utils';
import { authService } from '../services/api';

interface AuthContextValue {
  user: User | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (credentials: LoginCredentials) => Promise<void>;
  logout: () => void;
  refreshToken: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

interface AuthProviderProps {
  children: ReactNode;
}

export const AuthProvider: React.FC<AuthProviderProps> = ({ children }) => {
  const [user, setUser] = useState<User | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    // Check if user is already logged in
    const initAuth = async () => {
      const savedUser = storage.get<User>('user');
      const savedTokens = storage.get<AuthTokens>('tokens');

      if (savedUser && savedTokens) {
        // Check if token is still valid
        const isExpired = Date.now() > savedTokens.expiresIn * 1000;
        if (!isExpired) {
          setUser(savedUser);
        } else {
          // Try to refresh token
          try {
            await refreshToken();
          } catch (error) {
            // Refresh failed, clear storage
            storage.remove('user');
            storage.remove('tokens');
          }
        }
      }
      setIsLoading(false);
    };

    initAuth();
  }, []);

  const login = async (credentials: LoginCredentials) => {
    setIsLoading(true);
    try {
      const response = await authService.login(credentials);
      setUser(response.user);
      storage.set('user', response.user);
      storage.set('tokens', response.tokens);
    } catch (error) {
      throw error;
    } finally {
      setIsLoading(false);
    }
  };

  const logout = () => {
    setUser(null);
    storage.remove('user');
    storage.remove('tokens');
  };

  const refreshToken = async () => {
    try {
      const savedTokens = storage.get<AuthTokens>('tokens');
      if (!savedTokens) {
        throw new Error('No refresh token available');
      }

      const response = await authService.refreshToken(savedTokens.refreshToken);
      setUser(response.user);
      storage.set('user', response.user);
      storage.set('tokens', response.tokens);
    } catch (error) {
      logout();
      throw error;
    }
  };

  const value: AuthContextValue = {
    user,
    isAuthenticated: !!user,
    isLoading,
    login,
    logout,
    refreshToken,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};

export const useAuth = (): AuthContextValue => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};
